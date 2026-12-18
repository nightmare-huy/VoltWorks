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
    void allSixteenBitsRoundTrip() {
        int value = 0x89ABCDEF;
        assertEquals(value, VUData.combine(VUData.high(value), VUData.low(value)));
    }
}
