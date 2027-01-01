package com.callfreeze.app.core

import android.content.Context
import android.provider.Settings
import com.callfreeze.app.util.AppLogger
import com.callfreeze.app.util.ScheduleHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

object CallFreezeController {
    private val mutex = Mutex()
    private const val MAX_CONSECUTIVE_HEAL_FAILURES = 3
    @Volatile
    private var autoHealConsecutiveFailures = 0

    private val _state = MutableStateFlow(FreezeUiState())
    val state: StateFlow<FreezeUiState> = _state.asStateFlow()

    private val _simInfos = MutableStateFlow(
        listOf(SimInfo(0, "SIM 1"), SimInfo(1, "SIM 2"))
    )
    val simInfos: StateFlow<List<SimInfo>> = _simInfos.asStateFlow()

    private fun readBootCount(context: Context): Int = try {
        Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
    } catch (_: Throwable) {
        -1
    }

    suspend fun refreshState(context: Context) {
        val appCtx = context.applicationContext
        val backend = ShellBackend.resolveBackend(appCtx)
        val snap = FreezePrefs.getSnapshot(appCtx)
        val currentBoot = readBootCount(appCtx)
        val rebooted = snap != null &&
            snap.bootCount != -1 &&
            currentBoot != -1 &&
            snap.bootCount != currentBoot

        val clearedError = if (backend != BackendKind.NONE && _state.value.lastError?.contains("access", ignoreCase = true) == true) {
            null
        } else {
            _state.value.lastError
        }
        _state.value = FreezeUiState(
            isActive = snap != null,
            isBusy = false,
            activeReason = snap?.let { runCatching { FreezeReason.valueOf(it.reason) }.getOrDefault(FreezeReason.MANUAL) }
                ?: FreezeReason.MANUAL,
            activeSlots = snap?.activeSlots.orEmpty(),
            keep5gNrActive = snap?.keep5gNr ?: false,
            startedAtMillis = snap?.startedAtMillis ?: 0L,
            autoOffAtMillis = FreezePrefs.getAutoOffAtMillis(appCtx),
            savedMaskSummary = snap?.originalMasks?.values?.firstOrNull()?.take(8)?.plus("…"),
            backendLabel = backend.label,
            lastError = clearedError,
            needsRebootRestore = rebooted
        )
    }

    internal fun parseSimInfos(alphaRaw: String, stateRaw: String): List<SimInfo> {
        val alphaParts = if (alphaRaw.isBlank()) emptyList() else alphaRaw.split(",").map { it.trim() }
        val stateParts = if (stateRaw.isBlank()) emptyList() else stateRaw.split(",").map { it.trim().uppercase() }

        fun isSlotPresent(slot: Int): Boolean {
            if (stateParts.isEmpty()) return true
            if (slot >= stateParts.size) return false
            val st = stateParts[slot]
            return st.isNotEmpty() && st != "ABSENT"
        }

        fun slotLabel(slot: Int, present: Boolean): String {
            if (!present) return "No SIM"
            return alphaParts.getOrNull(slot)?.takeIf { it.isNotBlank() } ?: "SIM ${slot + 1}"
        }

        val sim1Present = isSlotPresent(0)
        val sim2Present = isSlotPresent(1)
        return listOf(
            SimInfo(0, slotLabel(0, sim1Present), isPresent = sim1Present),
            SimInfo(1, slotLabel(1, sim2Present), isPresent = sim2Present)
        )
    }

    internal fun shouldBlockNoSim(simInfos: List<SimInfo>): Boolean =
        simInfos.isNotEmpty() && simInfos.none { it.isPresent }

    internal fun resolveSafeSimMode(requested: SimSlotMode, simInfos: List<SimInfo>): SimSlotMode {
        val s1 = simInfos.getOrNull(0)?.isPresent ?: true
        val s2 = simInfos.getOrNull(1)?.isPresent ?: true
        return when {
            s1 && s2 -> requested
            s1 -> SimSlotMode.SIM_1
            s2 -> SimSlotMode.SIM_2
            else -> requested
        }
    }

    suspend fun refreshSimInfo(context: Context) {
        val appCtx = context.applicationContext
        val res = ShellBackend.execute(
            appCtx,
            "echo \"ALPHA:$(getprop gsm.sim.operator.alpha)\"; echo \"STATE:$(getprop gsm.sim.state)\"",
            timeoutSeconds = 4L,
            logCommand = false
        )
        val raw = res.getOrNull().orEmpty()
        if (raw.isNotBlank()) {
            val alpha = raw.lineSequence().firstOrNull { it.startsWith("ALPHA:") }?.removePrefix("ALPHA:").orEmpty()
            val state = raw.lineSequence().firstOrNull { it.startsWith("STATE:") }?.removePrefix("STATE:").orEmpty()
            val list = parseSimInfos(alpha, state)
            _simInfos.value = list
            val currentMode = FreezePrefs.getSimSlotMode(appCtx)
            val safeMode = resolveSafeSimMode(currentMode, list)
            if (safeMode != currentMode) {
                FreezePrefs.setSimSlotMode(appCtx, safeMode)
            }
        }
    }

    suspend fun toggle(
        context: Context,
        reason: FreezeReason = FreezeReason.MANUAL
    ): Result<Boolean> = mutex.withLock {
        val snap = FreezePrefs.getSnapshot(context.applicationContext)
        if (snap != null) {
            restoreLocked(context, reason = reason).map { false }
        } else {
            freezeLocked(
                context = context,
                slots = FreezePrefs.getSimSlotMode(context).slots,
                reason = reason,
                keep5gNr = FreezePrefs.isKeep5gNr(context),
                useCarrierOverride = FreezePrefs.isCarrierOverrideEnabled(context),
                scheduleTimerMinutes = if (reason == FreezeReason.MANUAL || reason == FreezeReason.TILE) {
                    FreezePrefs.getTimerMinutes(context).takeIf { it > 0 }
                } else null
            ).map { true }
        }
    }

    suspend fun freeze(
        context: Context,
        slots: List<Int> = FreezePrefs.getSimSlotMode(context).slots,
        reason: FreezeReason = FreezeReason.MANUAL,
        keep5gNr: Boolean = FreezePrefs.isKeep5gNr(context),
        useCarrierOverride: Boolean = FreezePrefs.isCarrierOverrideEnabled(context),
        scheduleTimerMinutes: Int? = if (reason == FreezeReason.MANUAL || reason == FreezeReason.TILE) {
            FreezePrefs.getTimerMinutes(context).takeIf { it > 0 }
        } else null
    ): Result<Unit> = mutex.withLock {
        freezeLocked(context, slots, reason, keep5gNr, useCarrierOverride, scheduleTimerMinutes)
    }

    private suspend fun freezeLocked(
        context: Context,
        slots: List<Int>,
        reason: FreezeReason,
        keep5gNr: Boolean,
        useCarrierOverride: Boolean,
        scheduleTimerMinutes: Int?
    ): Result<Unit> {
        val appCtx = context.applicationContext
        val backend = ShellBackend.resolveBackend(appCtx)
        if (backend == BackendKind.NONE) {
            val msg = "Shizuku or Root access required"
            _state.value = _state.value.copy(isBusy = false, backendLabel = backend.label, lastError = msg)
            return Result.failure(IllegalStateException(msg))
        }

        _state.value = _state.value.copy(isBusy = true, lastError = null, backendLabel = backend.label)
        if (shouldBlockNoSim(_simInfos.value)) {
            val msg = "No active SIM card detected"
            _state.value = _state.value.copy(isBusy = false, lastError = msg)
            return Result.failure(IllegalStateException(msg))
        }
        val preset = FreezePrefs.getEffectivePreset(appCtx)
        val presentSlots = _simInfos.value.filter { it.isPresent }.map { it.slot }
        val targetSlots = if (presentSlots.isNotEmpty()) {
            slots.distinct().filter { it in presentSlots }.ifEmpty { presentSlots }
        } else {
            slots.distinct().filter { it in 0..1 }.ifEmpty { listOf(0) }
        }
        val existingSnap = FreezePrefs.getSnapshot(appCtx)

        val savedMasks = existingSnap?.originalMasks?.toMutableMap() ?: mutableMapOf()
        val savedSettings = existingSnap?.savedSettings?.toMutableMap() ?: mutableMapOf()
        val disabledPkgs = existingSnap?.disabledPackages?.toMutableSet() ?: mutableSetOf()
        val overrideSlots = existingSnap?.usedCarrierOverrideSlots?.toMutableSet() ?: mutableSetOf()

        return try {
            // 1. Capture exact original state BEFORE changing any radio setting
            for (slot in targetSlots) {
                if (!preset.isLegacyAirplaneToggle && !savedMasks.containsKey(slot)) {
                    val rawMask = ShellBackend.execute(
                        appCtx,
                        "cmd phone get-allowed-network-types-for-users -s $slot",
                        timeoutSeconds = 6L
                    ).getOrNull().orEmpty()
                    val parsed = NetworkMask.parse(rawMask)
                    if (parsed != null) {
                        savedMasks[slot] = parsed
                    } else {
                        AppLogger.w("Controller", "Could not parse mask for slot $slot; fallback will be used on restore")
                    }
                }
                if (preset.usesSamsungSwitches) {
                    val suffix = if (slot == 0) "" else "${slot + 1}"
                    val num = if (slot == 0) "" else "$slot"
                    captureSetting(appCtx, savedSettings, "system", "voicecall_type$suffix")
                    captureSetting(appCtx, savedSettings, "system", "videocall_type$suffix")
                    captureSetting(appCtx, savedSettings, "system", "wifi_call_enable$num")
                    captureSetting(appCtx, savedSettings, "global", "preferred_network_mode$num")
                }
            }
            if (preset.usesSamsungSwitches) {
                captureSetting(appCtx, savedSettings, "global", "volte_vt_enabled")
                captureSetting(appCtx, savedSettings, "global", "enhanced_4g_mode_enabled")
            }
            if (preset.isLegacyAirplaneToggle) {
                captureSetting(appCtx, savedSettings, "global", "preferred_network_mode")
                captureSetting(appCtx, savedSettings, "global", "preferred_network_mode1")
                captureSetting(appCtx, savedSettings, "global", "preferred_network_mode2")
            }

            // Persist snapshot early so even a process kill can still exact-restore!
            val activeSlotsMerged = ((existingSnap?.activeSlots.orEmpty()) + targetSlots).distinct().sorted()
            val earlySnap = FreezeSnapshot(
                activeSlots = activeSlotsMerged,
                originalMasks = savedMasks.toMap(),
                savedSettings = savedSettings.toMap(),
                disabledPackages = disabledPkgs.toList(),
                usedCarrierOverrideSlots = overrideSlots.toList(),
                presetId = preset.name,
                reason = existingSnap?.reason ?: reason.name,
                keep5gNr = keep5gNr,
                startedAtMillis = existingSnap?.startedAtMillis ?: System.currentTimeMillis(),
                bootCount = readBootCount(appCtx)
            )
            FreezePrefs.setSnapshot(appCtx, earlySnap)

            // 2. Apply freeze commands
            val maskToApply = NetworkMask.targetMask(keep5gNr)
            var appliedAtLeastOne = false
            val failedSlots = mutableListOf<Int>()
            var lastFailure: String? = null

            if (preset.isLegacyAirplaneToggle) {
                val r1 = ShellBackend.execute(appCtx, "settings put global preferred_network_mode ${DevicePresetDetector.NETWORK_MODE_LTE_ONLY}")
                ShellBackend.execute(appCtx, "settings put global preferred_network_mode1 ${DevicePresetDetector.NETWORK_MODE_LTE_ONLY}")
                ShellBackend.execute(appCtx, "settings put global preferred_network_mode2 ${DevicePresetDetector.NETWORK_MODE_LTE_ONLY}")
                ShellBackend.execute(appCtx, "cmd connectivity airplane-mode enable && cmd connectivity airplane-mode disable", timeoutSeconds = 10L)
                appliedAtLeastOne = r1.isSuccess
                if (r1.isFailure) lastFailure = r1.exceptionOrNull()?.message
            } else {
                for (slot in targetSlots) {
                    if (preset.usesSamsungSwitches) {
                        val suffix = if (slot == 0) "" else "${slot + 1}"
                        val num = if (slot == 0) "" else "$slot"
                        ShellBackend.execute(appCtx, "settings put system voicecall_type$suffix 1")
                        ShellBackend.execute(appCtx, "settings put system videocall_type$suffix 1")
                        ShellBackend.execute(appCtx, "settings put system wifi_call_enable$num 0")
                        ShellBackend.execute(appCtx, "settings put global preferred_network_mode$num ${DevicePresetDetector.NETWORK_MODE_LTE_ONLY}")
                    }
                    val imsRes = ShellBackend.execute(appCtx, "cmd phone ims disable -s $slot", timeoutSeconds = 8L)
                    if (useCarrierOverride) {
                        val ovRes = ShellBackend.execute(appCtx, "cmd phone ims set-ims-service -s $slot -c -f 0,1 none", timeoutSeconds = 8L)
                        if (ovRes.isSuccess) overrideSlots.add(slot)
                    }
                    val maskRes = ShellBackend.execute(
                        appCtx,
                        "cmd phone set-allowed-network-types-for-users -s $slot $maskToApply",
                        timeoutSeconds = 8L
                    )
                    if (imsRes.isSuccess || maskRes.isSuccess) {
                        appliedAtLeastOne = true
                    } else {
                        failedSlots.add(slot)
                    }
                    if (maskRes.isFailure) {
                        lastFailure = maskRes.exceptionOrNull()?.message
                        if (slot !in failedSlots) failedSlots.add(slot)
                    }
                }
                if (preset.usesSamsungSwitches) {
                    ShellBackend.execute(appCtx, "settings put global volte_vt_enabled 0")
                    ShellBackend.execute(appCtx, "settings put global enhanced_4g_mode_enabled 0")
                }

                // Only disable non-persistent vendor IMS packages (protects Samsung & MediaTek HyperOS!)
                if (preset.disablesVendorImsPackage) {
                    for (pkg in DevicePresetDetector.CANDIDATE_VENDOR_IMS_PACKAGES) {
                        if (pkg in DevicePresetDetector.PROTECTED_IMS_PACKAGES) continue
                        if (isPackageInstalledAndSafeToDisable(appCtx, pkg)) {
                            val disRes = ShellBackend.execute(appCtx, "pm disable-user --user 0 $pkg", timeoutSeconds = 6L)
                            if (disRes.isSuccess) disabledPkgs.add(pkg)
                        }
                    }
                }
            }

            if (!appliedAtLeastOne) {
                FreezePrefs.setSnapshot(appCtx, existingSnap)
                val msg = lastFailure ?: "Device rejected CallFreeze commands"
                _state.value = _state.value.copy(isBusy = false, lastError = msg)
                return Result.failure(RuntimeException(msg))
            }

            val partialWarning = if (failedSlots.isNotEmpty()) {
                val names = failedSlots.joinToString(", ") { "SIM ${it + 1}" }
                "$names mask failed — check Logs"
            } else null

            val finalSnap = earlySnap.copy(
                disabledPackages = disabledPkgs.toList(),
                usedCarrierOverrideSlots = overrideSlots.toList()
            )
            FreezePrefs.setSnapshot(appCtx, finalSnap)

            // Schedule auto-off timer if requested; clear any expired timer on re-apply.
            if (scheduleTimerMinutes != null && scheduleTimerMinutes > 0) {
                val offAt = System.currentTimeMillis() + scheduleTimerMinutes * 60_000L
                FreezePrefs.setAutoOffAtMillis(appCtx, offAt)
                ScheduleHelper.scheduleAutoOff(appCtx, offAt)
            } else if (existingSnap == null || FreezePrefs.getAutoOffAtMillis(appCtx) in 1L..System.currentTimeMillis()) {
                FreezePrefs.setAutoOffAtMillis(appCtx, 0L)
                ScheduleHelper.cancelAutoOff(appCtx)
            }

            refreshStateInternal(appCtx, finalSnap, backend)
            autoHealConsecutiveFailures = 0
            if (partialWarning != null) {
                AppLogger.w("Controller", "Partial freeze warning: $partialWarning")
                _state.value = _state.value.copy(lastError = partialWarning)
            }
            AppLogger.i("Controller", "CallFreeze ON slots=$activeSlotsMerged reason=${reason.name} keep5g=$keep5gNr")
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            AppLogger.e("Controller", "freeze() failed", t)
            refreshStateInternal(appCtx, FreezePrefs.getSnapshot(appCtx), backend)
            _state.value = _state.value.copy(lastError = t.message)
            Result.failure(t)
        }
    }

    suspend fun restore(
        context: Context,
        reason: FreezeReason = FreezeReason.MANUAL
    ): Result<Unit> = mutex.withLock {
        restoreLocked(context, reason)
    }

    private suspend fun restoreLocked(
        context: Context,
        reason: FreezeReason
    ): Result<Unit> {
        val appCtx = context.applicationContext
        val backend = ShellBackend.resolveBackend(appCtx)
        if (backend == BackendKind.NONE) {
            val msg = "Shizuku or Root access required to restore"
            _state.value = _state.value.copy(isBusy = false, backendLabel = backend.label, lastError = msg)
            return Result.failure(IllegalStateException(msg))
        }

        _state.value = _state.value.copy(isBusy = true, lastError = null, backendLabel = backend.label)
        val snap = FreezePrefs.getSnapshot(appCtx)
        val preset = snap?.let { runCatching { PresetId.valueOf(it.presetId) }.getOrNull() }
            ?: FreezePrefs.getEffectivePreset(appCtx)
        val slots = snap?.activeSlots?.ifEmpty { listOf(0, 1) } ?: listOf(0, 1)

        return try {
            if (snap != null) {
                for (pkg in snap.disabledPackages) {
                    val enableRes = ShellBackend.execute(appCtx, "pm enable $pkg", timeoutSeconds = 6L)
                    if (enableRes.isFailure) {
                        AppLogger.w("Controller", "Failed to re-enable $pkg: ${enableRes.exceptionOrNull()?.message}")
                    }
                }
                for ((key, value) in snap.savedSettings) {
                    val idx = key.indexOf(':')
                    if (idx > 0) {
                        val ns = key.substring(0, idx)
                        val name = key.substring(idx + 1)
                        val setRes = if (value == FreezeSnapshot.NULL_SENTINEL) {
                            ShellBackend.execute(appCtx, "settings delete $ns $name", timeoutSeconds = 6L)
                        } else {
                            ShellBackend.execute(appCtx, "settings put $ns $name ${shellQuote(value)}", timeoutSeconds = 6L)
                        }
                        if (setRes.isFailure) {
                            AppLogger.w("Controller", "Failed to restore setting $ns:$name: ${setRes.exceptionOrNull()?.message}")
                        }
                    }
                }
            }

            if (preset.isLegacyAirplaneToggle) {
                val r = ShellBackend.execute(appCtx, "cmd connectivity airplane-mode enable && cmd connectivity airplane-mode disable", timeoutSeconds = 10L)
                if (r.isFailure) {
                    val msg = r.exceptionOrNull()?.message ?: if (snap != null) "Restore failed; snapshot kept" else "Emergency restore failed"
                    _state.value = _state.value.copy(isBusy = false, lastError = msg)
                    return Result.failure(RuntimeException(msg))
                }
            } else {
                var maskOk = true
                var anySlotSucceeded = false
                for (slot in slots) {
                    val origMask = snap?.originalMasks?.get(slot) ?: NetworkMask.FALLBACK_ALL
                    val rMask = ShellBackend.execute(
                        appCtx,
                        "cmd phone set-allowed-network-types-for-users -s $slot $origMask",
                        timeoutSeconds = 8L
                    )
                    if (rMask.isSuccess) anySlotSucceeded = true else maskOk = false
                    if (snap?.usedCarrierOverrideSlots?.contains(slot) == true || preset.usesSamsungSwitches) {
                        ShellBackend.execute(appCtx, "cmd phone ims clear-ims-service-override -s $slot || true", timeoutSeconds = 6L)
                    }
                    val rIms = ShellBackend.execute(appCtx, "cmd phone ims enable -s $slot", timeoutSeconds = 8L)
                    if (rIms.isSuccess) anySlotSucceeded = true
                }
                if (!anySlotSucceeded) {
                    val msg = if (snap != null) "Could not restore network — snapshot kept safely" else "Could not restore network — check Shizuku/Root"
                    AppLogger.w("Controller", msg)
                    _state.value = _state.value.copy(isBusy = false, lastError = msg)
                    return Result.failure(RuntimeException(msg))
                }
                if (!maskOk) {
                    AppLogger.w("Controller", "One or more slots returned failure while restoring mask")
                }
            }

            FreezePrefs.setSnapshot(appCtx, null)
            FreezePrefs.setAutoOffAtMillis(appCtx, 0L)
            autoHealConsecutiveFailures = 0
            ScheduleHelper.cancelAutoOff(appCtx)
            ScheduleHelper.cancelScreenOffRestore(appCtx)
            refreshStateInternal(appCtx, null, backend)
            AppLogger.i("Controller", "CallFreeze OFF (exact restore) reason=${reason.name}")
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            AppLogger.e("Controller", "restore() failed", t)
            _state.value = _state.value.copy(isBusy = false, lastError = t.message)
            Result.failure(t)
        }
    }

    /**
     * Checks active frozen slots for silent OEM mask resets and re-applies freeze if drift is confirmed.
     * Never fires on unreadable masks, legacy airplane toggle presets, or after 3 consecutive failures.
     */
    suspend fun healIfDrifted(context: Context): Boolean = mutex.withLock {
        val appCtx = context.applicationContext
        if (!FreezePrefs.isAutoHealEnabled(appCtx)) return@withLock false
        if (autoHealConsecutiveFailures >= MAX_CONSECUTIVE_HEAL_FAILURES) return@withLock false
        val snap = FreezePrefs.getSnapshot(appCtx) ?: return@withLock false
        val preset = runCatching { PresetId.valueOf(snap.presetId) }.getOrNull()
            ?: FreezePrefs.getEffectivePreset(appCtx)
        if (preset.isLegacyAirplaneToggle) return@withLock false

        val backend = ShellBackend.resolveBackend(appCtx)
        if (backend == BackendKind.NONE) return@withLock false

        val targetMask = NetworkMask.targetMask(snap.keep5gNr)
        val healedSlots = mutableListOf<Int>()
        var hadFailure = false

        for (slot in snap.activeSlots) {
            val raw = ShellBackend.execute(
                appCtx,
                "cmd phone get-allowed-network-types-for-users -s $slot",
                timeoutSeconds = 6L,
                logCommand = false
            ).getOrNull().orEmpty()
            val mask = NetworkMask.parse(raw) ?: continue
            if (NetworkMask.blocksLegacyVoice(mask)) continue

            // Confirmed silent drift — re-apply protection for this slot.
            if (preset.usesSamsungSwitches) {
                val suffix = if (slot == 0) "" else "${slot + 1}"
                val num = if (slot == 0) "" else "$slot"
                ShellBackend.execute(appCtx, "settings put system voicecall_type$suffix 1")
                ShellBackend.execute(appCtx, "settings put system videocall_type$suffix 1")
                ShellBackend.execute(appCtx, "settings put system wifi_call_enable$num 0")
                ShellBackend.execute(appCtx, "settings put global preferred_network_mode$num ${DevicePresetDetector.NETWORK_MODE_LTE_ONLY}")
            }
            ShellBackend.execute(appCtx, "cmd phone ims disable -s $slot", timeoutSeconds = 8L)
            if (slot in snap.usedCarrierOverrideSlots) {
                ShellBackend.execute(appCtx, "cmd phone ims set-ims-service -s $slot -c -f 0,1 none", timeoutSeconds = 8L)
            }
            val maskRes = ShellBackend.execute(
                appCtx,
                "cmd phone set-allowed-network-types-for-users -s $slot $targetMask",
                timeoutSeconds = 8L
            )
            if (maskRes.isSuccess) healedSlots.add(slot) else hadFailure = true
        }

        if (healedSlots.isNotEmpty()) {
            autoHealConsecutiveFailures = 0
            val names = healedSlots.joinToString(", ") { "SIM ${it + 1}" }
            AppLogger.i("AutoHeal", "Mask drift detected -> re-applied on $names")
            true
        } else if (hadFailure) {
            autoHealConsecutiveFailures++
            AppLogger.w("AutoHeal", "Re-apply failed ($autoHealConsecutiveFailures/$MAX_CONSECUTIVE_HEAL_FAILURES)")
            false
        } else {
            false
        }
    }

    data class LiveHealthReport(
        val ok: Boolean,
        val headline: String,
        val lines: List<String>
    )

    internal data class SlotHealthEvaluation(
        val ok: Boolean,
        val line: String
    )

    internal fun parseImsRegisteredForSlot(dumpsysPhone: String, slot: Int): Boolean? {
        if (dumpsysPhone.isBlank()) return null
        val phoneHeaderRegex = Regex("(?i)\\bphone\\s*(?:id)?\\s*[:=]\\s*(\\d+)")
        val imsStateRegex = Regex("(?i)\\bm?imsRegistered\\s*[:=]\\s*(true|false)\\b")
        var currentSlot: Int? = null
        val matches = mutableSetOf<Boolean>()
        for (line in dumpsysPhone.lineSequence()) {
            val header = phoneHeaderRegex.find(line)
            if (header != null) {
                currentSlot = header.groupValues[1].toIntOrNull()
            }
            if (currentSlot == slot) {
                val stateMatch = imsStateRegex.find(line)
                if (stateMatch != null) {
                    matches.add(stateMatch.groupValues[1].equals("true", ignoreCase = true))
                }
            }
        }
        return if (matches.size == 1) matches.first() else null
    }

    internal fun evaluateSlotHealth(
        slot: Int,
        mask: String?,
        imsRegistered: Boolean?,
        expectedFrozen: Boolean
    ): SlotHealthEvaluation {
        if (mask == null) {
            return SlotHealthEvaluation(ok = false, line = "SIM ${slot + 1}: Unreadable mask")
        }
        val legacyVoiceBlocked = NetworkMask.blocksLegacyVoice(mask)
        val nrText = if (NetworkMask.hasNr(mask)) "LTE+NR" else "LTE+"
        return when {
            legacyVoiceBlocked && imsRegistered == true -> {
                if (expectedFrozen) {
                    SlotHealthEvaluation(ok = false, line = "SIM ${slot + 1}: $nrText Only · IMS ON [IMS ON!]")
                } else {
                    SlotHealthEvaluation(ok = true, line = "SIM ${slot + 1}: $nrText Only · IMS ON [OK]")
                }
            }
            legacyVoiceBlocked && imsRegistered == false -> {
                if (expectedFrozen) {
                    SlotHealthEvaluation(ok = true, line = "SIM ${slot + 1}: Frozen ($nrText · IMS Off) [OK]")
                } else {
                    SlotHealthEvaluation(ok = false, line = "SIM ${slot + 1}: Frozen ($nrText · IMS Off) [Mismatch]")
                }
            }
            legacyVoiceBlocked -> {
                if (expectedFrozen) {
                    SlotHealthEvaluation(ok = true, line = "SIM ${slot + 1}: $nrText Only · IMS ? [OK]")
                } else {
                    SlotHealthEvaluation(ok = true, line = "SIM ${slot + 1}: $nrText Only [OK]")
                }
            }
            else -> {
                if (expectedFrozen) {
                    SlotHealthEvaluation(ok = false, line = "SIM ${slot + 1}: Reachable [Mismatch]")
                } else {
                    SlotHealthEvaluation(ok = true, line = "SIM ${slot + 1}: Reachable [OK]")
                }
            }
        }
    }

    suspend fun verifyLiveStatus(context: Context): LiveHealthReport {
        val appCtx = context.applicationContext
        val backend = ShellBackend.resolveBackend(appCtx)
        if (backend == BackendKind.NONE) {
            AppLogger.w("Verify", "No Shizuku or Root access")
            return LiveHealthReport(
                ok = false,
                headline = "No Access",
                lines = listOf("Shizuku or Root permission required")
            )
        }
        refreshSimInfo(appCtx)
        val presentSlots = _simInfos.value.filter { it.isPresent }.map { it.slot }.ifEmpty { listOf(0, 1) }
        val snap = FreezePrefs.getSnapshot(appCtx)
        val dumpsysPhone = ShellBackend.execute(
            appCtx,
            "dumpsys phone | grep -i -E \"phone ?id|imsRegistered\"",
            timeoutSeconds = 6L,
            logCommand = false
        ).getOrNull().orEmpty()

        val lines = mutableListOf<String>()
        var allMatch = true

        for (slot in presentSlots) {
            val raw = ShellBackend.execute(
                appCtx,
                "cmd phone get-allowed-network-types-for-users -s $slot",
                timeoutSeconds = 6L,
                logCommand = false
            ).getOrNull().orEmpty()
            val mask = NetworkMask.parse(raw)
            val imsReg = parseImsRegisteredForSlot(dumpsysPhone, slot)
            val expectedFrozen = snap != null && slot in snap.activeSlots
            val eval = evaluateSlotHealth(slot, mask, imsReg, expectedFrozen)
            if (!eval.ok) allMatch = false
            lines.add(eval.line)
        }
        val headline = when {
            !allMatch -> "Check slots"
            snap != null -> "Frozen · Verified"
            else -> "Reachable · Verified"
        }
        AppLogger.i("Verify", "$headline | ${lines.joinToString(" · ")}")
        return LiveHealthReport(ok = allMatch, headline = headline, lines = lines)
    }

    private suspend fun captureSetting(
        context: Context,
        target: MutableMap<String, String>,
        namespace: String,
        key: String
    ) {
        val mapKey = "$namespace:$key"
        if (target.containsKey(mapKey)) return
        val res = ShellBackend.execute(context, "settings get $namespace $key", timeoutSeconds = 4L, logCommand = false)
        val value = res.getOrNull()?.trim()
        if (value == null || value.equals("null", ignoreCase = true)) {
            target[mapKey] = FreezeSnapshot.NULL_SENTINEL
        } else {
            target[mapKey] = value
        }
    }

    private suspend fun isPackageInstalledAndSafeToDisable(context: Context, pkg: String): Boolean {
        val res = ShellBackend.execute(
            context,
            "dumpsys package $pkg | grep -i -E \"pkgFlags=|installed=true\"",
            timeoutSeconds = 6L,
            logCommand = false
        ).getOrNull().orEmpty()
        if (res.isBlank() || !res.contains("installed=true", ignoreCase = true)) return false
        if (Regex("\\bPERSISTENT\\b", RegexOption.IGNORE_CASE).containsMatchIn(res)) {
            AppLogger.i("Controller", "Skipping $pkg (PERSISTENT system package)")
            return false
        }
        return true
    }

    private fun shellQuote(value: String): String =
        "'" + value.replace("'", "'\"'\"'") + "'"

    private fun refreshStateInternal(context: Context, snap: FreezeSnapshot?, backend: BackendKind) {
        val currentBoot = readBootCount(context)
        val rebooted = snap != null && snap.bootCount != -1 && currentBoot != -1 && snap.bootCount != currentBoot
        _state.value = FreezeUiState(
            isActive = snap != null,
            isBusy = false,
            activeReason = snap?.let { runCatching { FreezeReason.valueOf(it.reason) }.getOrDefault(FreezeReason.MANUAL) }
                ?: FreezeReason.MANUAL,
            activeSlots = snap?.activeSlots.orEmpty(),
            keep5gNrActive = snap?.keep5gNr ?: false,
            startedAtMillis = snap?.startedAtMillis ?: 0L,
            autoOffAtMillis = FreezePrefs.getAutoOffAtMillis(context),
            savedMaskSummary = snap?.originalMasks?.values?.firstOrNull()?.take(8)?.plus("…"),
            backendLabel = backend.label,
            lastError = null,
            needsRebootRestore = rebooted
        )
    }
}
