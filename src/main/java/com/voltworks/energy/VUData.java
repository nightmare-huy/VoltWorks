package com.voltworks.energy;

/** Lossless 16-bit high/low encoding for ContainerData synchronization. */
public final class VUData {
    private VUData() {
    }

    public static int high(int value) {
        return (value >>> 16) & 0xFFFF;
    }

    public static int low(int value) {
        return value & 0xFFFF;
    }

    public static int combine(int high, int low) {
        return ((high & 0xFFFF) << 16) | (low & 0xFFFF);
    }
}
