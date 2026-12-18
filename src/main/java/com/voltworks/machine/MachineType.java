package com.voltworks.machine;

import com.voltworks.energy.VoltageTier;

public enum MachineType {
    GENERATOR("solid_fuel_generator", 4_000, false, true),
    BATBOX("batbox", 40_000, true, true),
    ELECTRIC_FURNACE("electric_furnace", 4_000, true, false),
    MACERATOR("macerator", 4_000, true, false),
    EXTRACTOR("extractor", 4_000, true, false),
    COMPRESSOR("compressor", 4_000, true, false);

    private final String blockName;
    private final int capacity;
    private final boolean receive;
    private final boolean extract;

    MachineType(String blockName, int capacity, boolean receive, boolean extract) {
        this.blockName = blockName;
        this.capacity = capacity;
        this.receive = receive;
        this.extract = extract;
    }

    public String getBlockName() {
        return blockName;
    }

    public int getCapacity() {
        return capacity;
    }

    public boolean canReceive() {
        return receive;
    }

    public boolean canExtract() {
        return extract;
    }

    public int getInputPacket() {
        return receive ? VoltageTier.LV.getMaxPacketVU() : 0;
    }

    public int getOutputPacket() {
        return extract ? VoltageTier.LV.getMaxPacketVU() : 0;
    }

    public boolean isGenerator() {
        return this == GENERATOR;
    }

    public boolean isBatBox() {
        return this == BATBOX;
    }

    public boolean hasCustomRecipe() {
        return this == MACERATOR || this == EXTRACTOR || this == COMPRESSOR;
    }
}
