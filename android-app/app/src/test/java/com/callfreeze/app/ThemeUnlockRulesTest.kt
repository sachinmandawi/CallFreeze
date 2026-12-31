package com.callfreeze.app

import com.callfreeze.app.ads.ThemeUnlockRules
import com.sachinmandawi.themes.ThemeCatalog
import com.sachinmandawi.themes.ThemeMode
import com.sachinmandawi.themes.ThemeSelection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeUnlockRulesTest {

    @Test
    fun sakuraIsFreeAndDarkStartsLocked() {
        val defaults = ThemeUnlockRules.normalizeUnlocked(emptySet())
        assertTrue(ThemeUnlockRules.isThemeUnlocked(ThemeCatalog.LIGHT_DEFAULT, defaults))
        assertFalse(ThemeUnlockRules.hasAnyDarkUnlocked(defaults))
        val safe = ThemeUnlockRules.resolveSafeSelection(
            ThemeSelection(mode = ThemeMode.DARK, lightThemeId = "unknown", darkThemeId = ThemeCatalog.DARK_DEFAULT),
            defaults,
            supportsMaterial = true
        )
        assertEquals(ThemeMode.LIGHT, safe.mode)
        assertEquals(ThemeCatalog.LIGHT_DEFAULT, safe.lightThemeId)
    }

    @Test
    fun materialGatedByApiAndUnlock() {
        val unlocked = setOf(ThemeUnlockRules.MATERIAL_UNLOCK_ID)
        assertEquals(
            ThemeMode.MATERIAL,
            ThemeUnlockRules.resolveSafeSelection(ThemeSelection(mode = ThemeMode.MATERIAL), unlocked, supportsMaterial = true).mode
        )
        assertEquals(
            ThemeMode.LIGHT,
            ThemeUnlockRules.resolveSafeSelection(ThemeSelection(mode = ThemeMode.MATERIAL), unlocked, supportsMaterial = false).mode
        )
    }
}
