package com.voltworks.energy;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class VUStorageTest {
    @Test
    void receivesAndExtractsWithinLvPacketLimit() {
        VUStorage storage = new VUStorage(4_000, VoltageTier.LV, true, true);

        assertEquals(32, storage.receiveVU(VoltageTier.LV, 100, false));
        assertEquals(32, storage.getStoredVU());
        assertEquals(32, storage.extractVU(VoltageTier.LV, 100, false));
        assertEquals(0, storage.getStoredVU());
    }

    @Test
    void simulationDoesNotChangeCharge() {
        VUStorage storage = new VUStorage(100);
        storage.setStoredVU(50);

        assertEquals(32, storage.receiveVU(VoltageTier.LV, 32, true));
        assertEquals(50, storage.getStoredVU());
        assertEquals(32, storage.extractVU(VoltageTier.LV, 32, true));
        assertEquals(50, storage.getStoredVU());
    }

    @Test
    void preventsOverflowAndNegativeTransfers() {
        VUStorage storage = new VUStorage(40);
        storage.setStoredVU(39);

        assertEquals(1, storage.receiveVU(VoltageTier.LV, 32, false));
        assertEquals(40, storage.getStoredVU());
        assertEquals(0, storage.receiveVU(VoltageTier.LV, 32, false));
        assertEquals(0, storage.receiveVU(VoltageTier.LV, -10, false));
        assertEquals(0, storage.extractVU(VoltageTier.LV, -1, false));
        assertEquals(40, storage.getStoredVU());
    }

    @Test
    void honorsReceiveAndExtractFlags() {
        VUStorage inputOnly = new VUStorage(100, VoltageTier.LV, true, false);
        VUStorage outputOnly = new VUStorage(100, VoltageTier.LV, false, true);
        inputOnly.setStoredVU(20);
        outputOnly.setStoredVU(20);

        assertEquals(0, inputOnly.extractVU(100, false));
        assertEquals(0, outputOnly.receiveVU(100, false));
        assertEquals(20, inputOnly.getStoredVU());
        assertEquals(20, outputOnly.getStoredVU());
    }

    @Test
    void rejectsMissingTierAndInvalidCapacity() {
        VUStorage storage = new VUStorage(100);
        assertEquals(0, storage.receiveVU(null, 32, false));
        assertEquals(0, storage.extractVU(null, 32, false));
        assertThrows(IllegalArgumentException.class, () -> new VUStorage(0));
        assertThrows(IllegalArgumentException.class, () -> storage.setStoredVU(-1));
    }

    @Test
    void loadingClampsChargeToCapacity() {
        VUStorage storage = new VUStorage(100);
        storage.setStoredVU(1_000);
        assertEquals(100, storage.getStoredVU());
        assertTrue(storage.isFull());
    }

    @Test
    void internalConsumptionWorksWithoutExternalExtraction() {
        VUStorage machine = new VUStorage(100, VoltageTier.LV, true, false);
        machine.setStoredVU(20);
        assertEquals(0, machine.extractVU(20, false));
        assertEquals(3, machine.consumeVU(3));
        assertEquals(17, machine.getStoredVU());
    }

    @Test
    void largeBuffersStillRespectLvPacketAndCapacity() {
        VUStorage storage = new VUStorage(40_000);
        storage.setStoredVU(39_990);
        assertEquals(10, storage.receiveVU(VoltageTier.LV, 32, false));
        assertEquals(40_000, storage.getStoredVU());
        assertEquals(32, storage.extractVU(VoltageTier.LV, 32, false));
        assertEquals(39_968, storage.getStoredVU());
    }

    @Test
    void lvExposesItsPacketAndDisplayName() {
        assertEquals(32, VoltageTier.LV.getMaxPacketVU());
        assertEquals("LV", VoltageTier.LV.getDisplayName());
        assertEquals(0, VoltageTier.LV.getTierId());
        assertTrue(VoltageTier.byName("lv").isPresent());
        assertTrue(VoltageTier.byId(99).isEmpty());
        assertTrue(VoltageTier.LV.isAtMost(VoltageTier.LV));
    }
}
