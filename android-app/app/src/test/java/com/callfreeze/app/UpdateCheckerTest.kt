package com.callfreeze.app

import com.callfreeze.app.util.UpdateChecker
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {

    @Test
    fun semverComparisonStripsSuffixes() {
        assertTrue(UpdateChecker.isNewerVersion("v1.0.1", "1.0.0"))
        assertTrue(UpdateChecker.isNewerVersion("1.1.0-beta.1", "1.0.9"))
        assertFalse(UpdateChecker.isNewerVersion("1.0.0+build12", "1.0.0"))
        assertFalse(UpdateChecker.isNewerVersion("0.9.9", "1.0.0"))
    }
}
