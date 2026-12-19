package com.voltworks.energy;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SideModeTest {
    @Test
    void wrenchCycleOrderIsInputOutputDisabled() {
        assertEquals(SideMode.OUTPUT, SideMode.INPUT.next());
        assertEquals(SideMode.DISABLED, SideMode.OUTPUT.next());
        assertEquals(SideMode.INPUT, SideMode.DISABLED.next());
    }

    @Test
    void acceptanceFlagsMatchTheMode() {
        assertTrue(SideMode.INPUT.accepts());
        assertFalse(SideMode.INPUT.provides());
        assertFalse(SideMode.INPUT.isDisabled());

        assertTrue(SideMode.OUTPUT.provides());
        assertFalse(SideMode.OUTPUT.accepts());

        assertTrue(SideMode.DISABLED.isDisabled());
        assertFalse(SideMode.DISABLED.accepts());
        assertFalse(SideMode.DISABLED.provides());
    }
}
