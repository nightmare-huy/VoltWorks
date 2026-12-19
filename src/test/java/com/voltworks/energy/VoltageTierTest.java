package com.voltworks.energy;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class VoltageTierTest {
    @Test
    void mvTierExistsAboveLvWith128Packet() {
        assertEquals(128, VoltageTier.MV.getMaxPacketVU());
        assertEquals("MV", VoltageTier.MV.getDisplayName());
        assertTrue(VoltageTier.LV.isAtMost(VoltageTier.MV));
        assertFalse(VoltageTier.MV.isAtMost(VoltageTier.LV));
    }

    @Test
    void tiersResolveByNameCaseInsensitively() {
        assertEquals(VoltageTier.MV, VoltageTier.byName("mv").orElseThrow());
        assertEquals(VoltageTier.MV, VoltageTier.byName("MV").orElseThrow());
        assertEquals(VoltageTier.LV, VoltageTier.byName(" lv ").orElseThrow());
        assertTrue(VoltageTier.byName("HV").isEmpty());
    }

    @Test
    void tierIdsFollowDeclarationOrder() {
        assertEquals(0, VoltageTier.LV.getTierId());
        assertEquals(1, VoltageTier.MV.getTierId());
        assertEquals(VoltageTier.MV, VoltageTier.byId(1).orElseThrow());
    }

    @Test
    void storageRejectsHigherTierThanConfiguredInput() {
        VUStorage lvOnly = new VUStorage(4_000, VoltageTier.LV, VoltageTier.LV, true, false);

        assertEquals(0, lvOnly.receiveVU(VoltageTier.MV, 128, false));
        assertEquals(0, lvOnly.getStoredVU());
        assertEquals(32, lvOnly.receiveVU(VoltageTier.LV, 32, false));
    }

    @Test
    void capacityCanBeResizedAtRuntime() {
        VUStorage storage = new VUStorage(4_000);
        storage.setStoredVU(4_000);
        storage.setCapacity(14_000);
        assertEquals(14_000, storage.getMaxVU());
        assertEquals(4_000, storage.getStoredVU());

        storage.setCapacity(2_000);
        assertEquals(2_000, storage.getStoredVU());
        assertThrows(IllegalArgumentException.class, () -> storage.setCapacity(0));
    }
}
