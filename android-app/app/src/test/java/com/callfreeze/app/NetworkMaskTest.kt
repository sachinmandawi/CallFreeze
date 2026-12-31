package com.callfreeze.app

import com.callfreeze.app.core.NetworkMask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkMaskTest {

    @Test
    fun parsesJioPipeSeparatedOutput() {
        val raw = "GPRS|EDGE|UMTS|HSDPA|HSUPA|HSPA|LTE|HSPA+|GSM|LTE_CA"
        assertEquals("01001101001110000111", NetworkMask.parse(raw))
        assertFalse(NetworkMask.hasNr(NetworkMask.parse(raw)!!))
        assertFalse(NetworkMask.blocksLegacyVoice(NetworkMask.parse(raw)!!))
    }

    @Test
    fun parsesAirtelPipeSeparatedWithNr() {
        val raw = "GPRS|EDGE|UMTS|CDMA|CDMA - EvDo rev. 0|CDMA - EvDo rev. A|CDMA - 1xRTT|HSDPA|HSUPA|HSPA|CDMA - EvDo rev. B|LTE|CDMA - eHRPD|HSPA+|GSM|TD_SCDMA|LTE_CA|NR"
        assertEquals("11011111101111111111", NetworkMask.parse(raw))
        assertTrue(NetworkMask.hasNr(NetworkMask.parse(raw)!!))
    }

    @Test
    fun lteOnlyAndLteNrMasksBlockLegacyVoice() {
        assertTrue(NetworkMask.blocksLegacyVoice(NetworkMask.LTE_ONLY))
        assertFalse(NetworkMask.hasNr(NetworkMask.LTE_ONLY))
        assertEquals("01000001000000000000", NetworkMask.parse("LTE|LTE_CA"))

        assertTrue(NetworkMask.blocksLegacyVoice(NetworkMask.LTE_NR_ONLY))
        assertTrue(NetworkMask.hasNr(NetworkMask.LTE_NR_ONLY))
        assertEquals("11000001000000000000", NetworkMask.parse("LTE|LTE_CA|NR"))
    }
}
