package com.callfreeze.app

import com.callfreeze.app.core.CallFreezeController
import com.callfreeze.app.core.NetworkMask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

    @Test
    fun verifyStatusDoesNotMislabelLteNrOnlyWithImsOnAsFrozen() {
        val eval = CallFreezeController.evaluateSlotHealth(
            slot = 0,
            mask = NetworkMask.LTE_NR_ONLY,
            imsRegistered = true,
            expectedFrozen = false
        )
        assertTrue(eval.ok)
        assertEquals("SIM 1: LTE+NR Only · IMS ON [OK]", eval.line)

        val unknownIms = CallFreezeController.evaluateSlotHealth(
            slot = 0,
            mask = NetworkMask.LTE_NR_ONLY,
            imsRegistered = null,
            expectedFrozen = false
        )
        assertTrue(unknownIms.ok)
        assertEquals("SIM 1: LTE+NR Only [OK]", unknownIms.line)
    }

    @Test
    fun verifyStatusDetectsMismatchAndImsLeak() {
        val leftover = CallFreezeController.evaluateSlotHealth(
            slot = 0,
            mask = NetworkMask.LTE_ONLY,
            imsRegistered = false,
            expectedFrozen = false
        )
        assertFalse(leftover.ok)
        assertTrue(leftover.line.contains("Mismatch"))

        val imsLeak = CallFreezeController.evaluateSlotHealth(
            slot = 0,
            mask = NetworkMask.LTE_NR_ONLY,
            imsRegistered = true,
            expectedFrozen = true
        )
        assertFalse(imsLeak.ok)
        assertTrue(imsLeak.line.contains("IMS ON!"))

        val trueFrozen = CallFreezeController.evaluateSlotHealth(
            slot = 0,
            mask = NetworkMask.LTE_ONLY,
            imsRegistered = false,
            expectedFrozen = true
        )
        assertTrue(trueFrozen.ok)
        assertEquals("SIM 1: Frozen (LTE+ · IMS Off) [OK]", trueFrozen.line)
    }

    @Test
    fun parsesImsRegisteredPerSlotSafely() {
        val sample = """
            Phone Id=0
              mImsRegistered=true
            Phone Id=1
              mImsRegistered=false
        """.trimIndent()
        assertEquals(true, CallFreezeController.parseImsRegisteredForSlot(sample, 0))
        assertEquals(false, CallFreezeController.parseImsRegisteredForSlot(sample, 1))
        assertNull(CallFreezeController.parseImsRegisteredForSlot(sample, 2))

        val contradictory = """
            Phone Id=0
              mImsRegistered=true
              mImsRegistered=false
        """.trimIndent()
        assertNull(CallFreezeController.parseImsRegisteredForSlot(contradictory, 0))
    }

    @Test
    fun handlesEdgeCaseModemOutputsSafely() {
        assertEquals("11000001000000000000", NetworkMask.parse("allowed_network_types=11000001000000000000"))
        assertEquals("11000001000000000000", NetworkMask.parse("LTE | LTE_CA | NR"))
        assertNull(NetworkMask.parse(""))
        assertNull(NetworkMask.parse("unknown"))
        assertFalse(NetworkMask.blocksLegacyVoice("00000000000000000000"))
    }
}
