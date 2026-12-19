package com.voltworks.block;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CableConnectionTest {
    @Test
    void cutTogglesBetweenConnectedAndDisabled() {
        assertEquals(CableConnection.DISABLED, CableConnection.CONNECTED.toggleCut());
        assertEquals(CableConnection.CONNECTED, CableConnection.DISABLED.toggleCut());
        assertEquals(CableConnection.NONE, CableConnection.NONE.toggleCut());
    }

    @Test
    void onlyConnectedSidesRenderAndConduct() {
        assertTrue(CableConnection.CONNECTED.hasArm());
        assertTrue(CableConnection.CONNECTED.conducts());

        assertFalse(CableConnection.DISABLED.hasArm());
        assertFalse(CableConnection.DISABLED.conducts());

        assertFalse(CableConnection.NONE.hasArm());
        assertFalse(CableConnection.NONE.conducts());
    }
}
