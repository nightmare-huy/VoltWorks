package com.voltworks.energy;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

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

    @Test
    void signedShortWireFormatStillReconstructsCharge() {
        // ClientboundContainerSetDataPacket writes ContainerData ints as signed
        // shorts, so the client-side SimpleContainerData sees sign-extended
        // values (e.g. low=40000 arrives as -25536). combine() must mask both
        // halves back to 16 bits or every charge above 32767 VU would corrupt.
        for (int value : new int[]{32_767, 32_768, 40_000, 65_535, 65_536, 100_000, 4_000_000, 0x89ABCDEF}) {
            int highOnWire = (short) VUData.high(value);
            int lowOnWire = (short) VUData.low(value);
            assertEquals(value, VUData.combine(highOnWire, lowOnWire),
                    "Signed short wire format must not corrupt VU value: " + value);
        }
    }
}
