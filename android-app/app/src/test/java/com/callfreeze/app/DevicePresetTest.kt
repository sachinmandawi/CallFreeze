package com.callfreeze.app

import com.callfreeze.app.core.DevicePresetDetector
import com.callfreeze.app.core.PresetId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DevicePresetTest {

    @Test
    fun detectsXiaomiHyperOsSafely() {
        val preset = DevicePresetDetector.detect(
            DevicePresetDetector.DeviceProfile(
                manufacturer = "Xiaomi",
                brand = "Redmi",
                fingerprint = "Redmi/air_in/air:15/AP3A.240905.015.A2/OS2.0.209.0.VGQINXM:user/release-keys",
                sdkInt = 35
            )
        )
        assertEquals(PresetId.XIAOMI_HYPEROS, preset)
        assertFalse(preset.disablesVendorImsPackage)
    }

    @Test
    fun samsungNeverDisablesImsPackage() {
        val preset = DevicePresetDetector.detect(
            DevicePresetDetector.DeviceProfile(manufacturer = "samsung", brand = "samsung", sdkInt = 34)
        )
        assertEquals(PresetId.SAMSUNG_ONE_UI, preset)
        assertFalse(preset.disablesVendorImsPackage)
        assertTrue(preset.usesSamsungSwitches)
        assertTrue("com.sec.imsservice" in DevicePresetDetector.PROTECTED_IMS_PACKAGES)
    }

    @Test
    fun detectsLegacyAndroid10() {
        val preset = DevicePresetDetector.detect(
            DevicePresetDetector.DeviceProfile(manufacturer = "Google", brand = "google", sdkInt = 29)
        )
        assertEquals(PresetId.LEGACY_ANDROID_9_11, preset)
    }
}
