package com.voltworks.machine;

import com.voltworks.energy.VoltageTier;

public enum MachineType {
    GENERATOR("solid_fuel_generator", 4_000, false, true),
    BATBOX("batbox", 40_000, true, true),
    MFE("mfe", 400_000, true, true, VoltageTier.MV, VoltageTier.MV),
    ELECTRIC_FURNACE("electric_furnace", 4_000, true, false),
    MACERATOR("macerator", 4_000, true, false),
    EXTRACTOR("extractor", 4_000, true, false),
    COMPRESSOR("compressor", 4_000, true, false);

    private final String blockName;
    private final int capacity;
    private final boolean receive;
    private final boolean extract;
    private final VoltageTier inputTier;
    private final VoltageTier outputTier;

    MachineType(String blockName, int capacity, boolean receive, boolean extract) {
        this(blockName, capacity, receive, extract, VoltageTier.LV, VoltageTier.LV);
    }

    MachineType(String blockName, int capacity, boolean receive, boolean extract,
                VoltageTier inputTier, VoltageTier outputTier) {
        this.blockName = blockName;
        this.capacity = capacity;
        this.receive = receive;
        this.extract = extract;
        this.inputTier = inputTier;
        this.outputTier = outputTier;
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

    public VoltageTier getInputTier() {
        return inputTier;
    }

    public VoltageTier getOutputTier() {
        return outputTier;
    }

    public int getInputPacket() {
        return receive ? inputTier.getMaxPacketVU() : 0;
    }

    public int getOutputPacket() {
        return extract ? outputTier.getMaxPacketVU() : 0;
    }

    public boolean isGenerator() {
        return this == GENERATOR;
    }

    public boolean isBatBox() {
        return this == BATBOX;
    }

    public boolean isMfe() {
        return this == MFE;
    }

    /** Battery boxes (BatBox, MFE) share slot layout and wrench behaviour. */
    public boolean isBatteryBox() {
        return isBatBox() || isMfe();
    }

    /** Input/output slots before the upgrade column (2 for battery boxes). */
    public int getMachineSlots() {
        return isGenerator() || isBatteryBox() ? 2 : 3;
    }

    /** The MFE carries four upgrade modules, every other type two. */
    public int getUpgradeSlots() {
        return isMfe() ? 4 : 2;
    }

    /** Container index of the first upgrade slot. */
    public int getUpgradeSlotStart() {
        return isMfe() ? 2 : 3;
    }

    /** Container size: upgrade start plus upgrade count. */
    public int getSlotCount() {
        return getUpgradeSlotStart() + getUpgradeSlots();
    }

    public boolean isUpgradeSlot(int slot) {
        return slot >= getUpgradeSlotStart() && slot < getSlotCount();
    }

    public boolean hasCustomRecipe() {
        return this == MACERATOR || this == EXTRACTOR || this == COMPRESSOR;
    }
}
