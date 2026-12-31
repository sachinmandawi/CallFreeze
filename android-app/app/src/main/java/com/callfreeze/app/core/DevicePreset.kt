package com.callfreeze.app.core

import android.os.Build
import java.util.Locale

enum class PresetId(
    val title: String,
    val badge: String,
    val description: String,
    val disablesVendorImsPackage: Boolean,
    val usesSamsungSwitches: Boolean,
    val isLegacyAirplaneToggle: Boolean
) {
    XIAOMI_HYPEROS(
        title = "Xiaomi HyperOS / MIUI",
        badge = "Safe",
        description = "Disables VoLTE IMS and blocks 2G/3G fallback. Never disables persistent com.mediatek.ims.",
        disablesVendorImsPackage = false,
        usesSamsungSwitches = false,
        isLegacyAirplaneToggle = false
    ),
    STOCK_PIXEL(
        title = "Stock / Pixel / Nothing",
        badge = "Clean",
        description = "Standard AOSP Android 12+ IMS disable + allowed network mask.",
        disablesVendorImsPackage = false,
        usesSamsungSwitches = false,
        isLegacyAirplaneToggle = false
    ),
    SAMSUNG_ONE_UI(
        title = "Samsung One UI",
        badge = "Bootloop Safe",
        description = "Uses One UI VoLTE switches instead of disabling com.sec.imsservice.",
        disablesVendorImsPackage = false,
        usesSamsungSwitches = true,
        isLegacyAirplaneToggle = false
    ),
    ONEPLUS_OXYGENOS(
        title = "OnePlus / ColorOS / realme",
        badge = "Strict",
        description = "Disables IMS plus non-persistent Qualcomm/MediaTek IMS package if safe.",
        disablesVendorImsPackage = true,
        usesSamsungSwitches = false,
        isLegacyAirplaneToggle = false
    ),
    VIVO_ORIGINOS(
        title = "vivo / iQOO",
        badge = "Strict",
        description = "Disables IMS plus non-persistent vendor IMS package if safe.",
        disablesVendorImsPackage = true,
        usesSamsungSwitches = false,
        isLegacyAirplaneToggle = false
    ),
    UNIVERSAL(
        title = "Universal (Android 12+)",
        badge = "Auto",
        description = "Standard IMS disable + allowed network mask. Only touches non-persistent IMS packages.",
        disablesVendorImsPackage = true,
        usesSamsungSwitches = false,
        isLegacyAirplaneToggle = false
    ),
    LEGACY_ANDROID_9_11(
        title = "Android 9–11 Legacy",
        badge = "Legacy",
        description = "Uses preferred_network_mode=11 (LTE Only) with quick airplane mode cycle.",
        disablesVendorImsPackage = false,
        usesSamsungSwitches = false,
        isLegacyAirplaneToggle = true
    )
}

object DevicePresetDetector {
    const val NETWORK_MODE_LTE_ONLY = "11"
    const val NETWORK_MODE_RESTORE_FALLBACK = "10"

    val PROTECTED_IMS_PACKAGES = setOf(
        "com.sec.imsservice",
        "com.samsung.android.imsservice"
    )

    val CANDIDATE_VENDOR_IMS_PACKAGES = listOf(
        "org.codeaurora.ims",
        "com.mediatek.ims"
    )

    data class DeviceProfile(
        val manufacturer: String = "",
        val brand: String = "",
        val display: String = "",
        val fingerprint: String = "",
        val sdkInt: Int
    )

    private data class Signal(
        val preset: PresetId,
        val token: String,
        val weight: Int,
        val matchRom: Boolean
    ) {
        private val regex = Regex("(^|[^a-z0-9])${Regex.escape(token)}([^a-z0-9]|$)")
        fun matchesRom(text: String): Boolean = matchRom && regex.containsMatchIn(text)
    }

    private val signals = listOf(
        Signal(PresetId.SAMSUNG_ONE_UI, "samsung", 100, false),
        Signal(PresetId.XIAOMI_HYPEROS, "xiaomi", 100, false),
        Signal(PresetId.XIAOMI_HYPEROS, "redmi", 100, false),
        Signal(PresetId.XIAOMI_HYPEROS, "poco", 100, false),
        Signal(PresetId.ONEPLUS_OXYGENOS, "oneplus", 100, false),
        Signal(PresetId.VIVO_ORIGINOS, "vivo", 100, false),
        Signal(PresetId.VIVO_ORIGINOS, "iqoo", 100, false),
        Signal(PresetId.STOCK_PIXEL, "google", 100, false),
        Signal(PresetId.STOCK_PIXEL, "motorola", 100, false),
        Signal(PresetId.STOCK_PIXEL, "nothing", 100, false),
        Signal(PresetId.ONEPLUS_OXYGENOS, "coloros", 85, true),
        Signal(PresetId.ONEPLUS_OXYGENOS, "realme ui", 85, true),
        Signal(PresetId.ONEPLUS_OXYGENOS, "oxygenos", 85, true),
        Signal(PresetId.VIVO_ORIGINOS, "originos", 85, true),
        Signal(PresetId.VIVO_ORIGINOS, "funtouch", 85, true),
        Signal(PresetId.XIAOMI_HYPEROS, "hyperos", 85, true),
        Signal(PresetId.XIAOMI_HYPEROS, "miui", 85, true)
    )

    fun detectCurrent(): PresetId = detect(
        DeviceProfile(
            manufacturer = Build.MANUFACTURER.orEmpty(),
            brand = Build.BRAND.orEmpty(),
            display = Build.DISPLAY.orEmpty(),
            fingerprint = Build.FINGERPRINT.orEmpty(),
            sdkInt = Build.VERSION.SDK_INT
        )
    )

    fun detect(profile: DeviceProfile): PresetId {
        if (profile.sdkInt < 31) {
            return if (profile.sdkInt >= 28) PresetId.LEGACY_ANDROID_9_11 else PresetId.UNIVERSAL
        }
        val mfg = profile.manufacturer.lowercase(Locale.ROOT).trim()
        val brand = profile.brand.lowercase(Locale.ROOT).trim()
        val disp = profile.display.lowercase(Locale.ROOT).trim()
        val fp = profile.fingerprint.lowercase(Locale.ROOT).trim()

        val scores = mutableMapOf<PresetId, Int>()
        for (s in signals) {
            val score = when {
                mfg == s.token || brand == s.token -> s.weight
                s.matchesRom(disp) -> s.weight - 10
                s.matchesRom(fp) -> s.weight - 15
                else -> 0
            }
            if (score > 0) {
                scores[s.preset] = maxOf(scores[s.preset] ?: 0, score)
            }
        }
        val ranked = scores.entries.sortedByDescending { it.value }
        val first = ranked.firstOrNull()
        val second = ranked.getOrNull(1)
        return if (first != null && (second == null || first.value > second.value)) {
            first.key
        } else {
            PresetId.UNIVERSAL
        }
    }

    fun previewOnCommands(
        preset: PresetId,
        slot: Int,
        keep5gNr: Boolean,
        useCarrierOverride: Boolean
    ): List<String> {
        val mask = NetworkMask.targetMask(keep5gNr)
        val suffix = if (slot == 0) "" else "${slot + 1}"
        val num = if (slot == 0) "" else "$slot"
        return buildList {
            if (preset.isLegacyAirplaneToggle) {
                add("settings put global preferred_network_mode $NETWORK_MODE_LTE_ONLY")
                add("settings put global preferred_network_mode1 $NETWORK_MODE_LTE_ONLY")
                add("settings put global preferred_network_mode2 $NETWORK_MODE_LTE_ONLY")
                add("cmd connectivity airplane-mode enable && cmd connectivity airplane-mode disable")
            } else {
                if (preset.usesSamsungSwitches) {
                    add("settings put system voicecall_type$suffix 1")
                    add("settings put system videocall_type$suffix 1")
                    add("settings put system wifi_call_enable$num 0")
                    add("settings put global volte_vt_enabled 0")
                    add("settings put global enhanced_4g_mode_enabled 0")
                    add("settings put global preferred_network_mode$num $NETWORK_MODE_LTE_ONLY")
                }
                add("cmd phone ims disable -s $slot")
                if (useCarrierOverride) {
                    add("cmd phone ims set-ims-service -s $slot -c -f 0,1 none")
                }
                add("cmd phone set-allowed-network-types-for-users -s $slot $mask")
                if (preset.disablesVendorImsPackage) {
                    add("# Non-persistent IMS package only (if safe)")
                }
            }
        }
    }

    fun previewOffCommands(preset: PresetId, slot: Int): List<String> {
        val suffix = if (slot == 0) "" else "${slot + 1}"
        val num = if (slot == 0) "" else "$slot"
        return buildList {
            if (preset.isLegacyAirplaneToggle) {
                add("settings put global preferred_network_mode {{SAVED}}")
                add("cmd connectivity airplane-mode enable && cmd connectivity airplane-mode disable")
            } else {
                add("cmd phone set-allowed-network-types-for-users -s $slot {{SAVED_MASK}}")
                if (preset.usesSamsungSwitches) {
                    add("settings put system voicecall_type$suffix {{SAVED}}")
                    add("settings put system videocall_type$suffix {{SAVED}}")
                    add("settings put system wifi_call_enable$num {{SAVED}}")
                    add("settings put global volte_vt_enabled {{SAVED}}")
                    add("settings put global enhanced_4g_mode_enabled {{SAVED}}")
                    add("settings put global preferred_network_mode$num {{SAVED}}")
                }
                add("cmd phone ims clear-ims-service-override -s $slot || true")
                add("cmd phone ims enable -s $slot")
                if (preset.disablesVendorImsPackage) {
                    add("pm enable {{DISABLED_IMS_PKG}} (if any)")
                }
            }
        }
    }
}
