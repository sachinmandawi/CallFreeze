package com.callfreeze.app

import com.callfreeze.app.core.CallFreezeController
import com.callfreeze.app.core.SimSlotMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SimInfoParserTest {

    @Test
    fun dualSimLoadedDetectsBothCarriers() {
        val list = CallFreezeController.parseSimInfos("airtel,Jio", "LOADED,LOADED")
        assertEquals(2, list.size)
        assertTrue(list[0].isPresent)
        assertEquals("airtel", list[0].label)
        assertTrue(list[1].isPresent)
        assertEquals("Jio", list[1].label)
        assertEquals(SimSlotMode.BOTH, CallFreezeController.resolveSafeSimMode(SimSlotMode.BOTH, list))
    }

    @Test
    fun singleSimSlot1DisablesSlot2AndBoth() {
        val list = CallFreezeController.parseSimInfos("airtel,", "LOADED,ABSENT")
        assertTrue(list[0].isPresent)
        assertEquals("airtel", list[0].label)
        assertFalse(list[1].isPresent)
        assertEquals("No SIM", list[1].label)
        assertEquals(SimSlotMode.SIM_1, CallFreezeController.resolveSafeSimMode(SimSlotMode.BOTH, list))
        assertEquals(SimSlotMode.SIM_1, CallFreezeController.resolveSafeSimMode(SimSlotMode.SIM_2, list))
    }

    @Test
    fun singleSimSlot2OnlyResolvesToSim2() {
        val list = CallFreezeController.parseSimInfos(",Jio", "ABSENT,LOADED")
        assertFalse(list[0].isPresent)
        assertEquals("No SIM", list[0].label)
        assertTrue(list[1].isPresent)
        assertEquals("Jio", list[1].label)
        assertEquals(SimSlotMode.SIM_2, CallFreezeController.resolveSafeSimMode(SimSlotMode.BOTH, list))
        assertEquals(SimSlotMode.SIM_2, CallFreezeController.resolveSafeSimMode(SimSlotMode.SIM_1, list))
    }

    @Test
    fun blankSimStateFailsOpen() {
        val list = CallFreezeController.parseSimInfos("airtel,Jio", "")
        assertTrue(list[0].isPresent)
        assertTrue(list[1].isPresent)
    }

    @Test
    fun singleSlotDeviceDisablesSlot2() {
        val list = CallFreezeController.parseSimInfos("Jio", "LOADED")
        assertTrue(list[0].isPresent)
        assertFalse(list[1].isPresent)
        assertFalse(CallFreezeController.shouldBlockNoSim(list))
        assertEquals(SimSlotMode.SIM_1, CallFreezeController.resolveSafeSimMode(SimSlotMode.BOTH, list))
    }

    @Test
    fun noSimInsertedIsDetectedAndBlocked() {
        val list = CallFreezeController.parseSimInfos(",", "ABSENT,ABSENT")
        assertFalse(list[0].isPresent)
        assertFalse(list[1].isPresent)
        assertTrue(CallFreezeController.shouldBlockNoSim(list))
        assertFalse(CallFreezeController.shouldBlockNoSim(emptyList()))
    }
}
