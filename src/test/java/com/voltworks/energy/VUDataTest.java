package com.voltworks.energy;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class VUDataTest {
    @Test
    void batBoxCapacitySurvivesShortEncoding() {
        int value = 40_000;
        int high = VUData.high(value);
        int low = VUData.low(value);
        assertEquals(0, high);
        assertEquals(40_000, low);
        assertEquals(value, VUData.combine(high, low));
    }

    @Test
    void valuesAboveSignedShortRangeRoundTripWithoutOverflow() {
        for (int value : new int[]{32_768, 40_000, 65_535, 65_536, 100_000, 1_000_000}) {
            assertEquals(value, VUData.combine(VUData.high(value), VUData.low(value)),
                    "VU value must survive ContainerData synchronization: " + value);
            assertTrue(VUData.high(value) >= 0 && VUData.high(value) <= 0xFFFF);
            assertTrue(VUData.low(value) >= 0 && VUData.low(value) <= 0xFFFF);
        }
    }

    @Test
    void allSixteenBitsRoundTrip() {
        int value = 0x89ABCDEF;
        assertEquals(value, VUData.combine(VUData.high(value), VUData.low(value)));
    }
}
