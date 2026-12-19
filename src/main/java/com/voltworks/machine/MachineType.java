package com.voltworks.machine;

import com.voltworks.energy.VoltageTier;

public enum MachineType {
    GENERATOR("solid_fuel_generator", 4_000, false, true),
    BATBOX("batbox", 40_000, true, true),
    MFE("mfe", 400_000, true, true, VoltageTier.MV, VoltageTier.MV),
    ELECTRIC_FURNACE("electric_furnace", 4_000, true, false),
    MACERATOR("macerator", 4_000, true, false),
    EXTRACTOR("extractor", 4_000, true, false),
    COMPRESSOR("compressor", 4_000, true, false),
    MV_MACERATOR("mv_macerator", 16_000, true, false, VoltageTier.MV, VoltageTier.MV),
    MV_COMPRESSOR("mv_compressor", 16_000, true, false, VoltageTier.MV, VoltageTier.MV),
    MV_EXTRACTOR("mv_extractor", 16_000, true, false, VoltageTier.MV, VoltageTier.MV),
    MV_ELECTRIC_FURNACE("mv_electric_furnace", 16_000, true, false, VoltageTier.MV, VoltageTier.MV),
    ELECTRIC_BLAST_FURNACE("electric_blast_furnace", 16_000, true, false, VoltageTier.MV, VoltageTier.MV),
    METAL_FORMER("metal_former", 16_000, true, false, VoltageTier.MV, VoltageTier.MV),
    BRONZE_BOILER("bronze_boiler", 0, false, false),
    STEEL_BOILER("steel_boiler", 0, false, false, VoltageTier.MV, VoltageTier.MV),
    ELECTROLYZER("electrolyzer", 16_000, true, false, VoltageTier.MV, VoltageTier.MV),
    CENTRIFUGE("centrifuge", 16_000, true, false, VoltageTier.MV, VoltageTier.MV),
    INDUSTRIAL_BLAST_FURNACE("industrial_blast_furnace", 16_000, true, false, VoltageTier.MV, VoltageTier.MV),
    ORE_GRINDER("ore_grinder", 16_000, true, false, VoltageTier.MV, VoltageTier.MV),
    STEEL_TANK("steel_tank", 0, false, false),
    LARGE_STEAM_TURBINE("large_steam_turbine", 16_000, false, true, VoltageTier.MV, VoltageTier.MV),
    MULTIBLOCK_HATCH("multiblock_hatch", 0, false, false);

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

    /** Fuel boilers: burn solid fuel with water to make steam, no VU buffer. */
    public boolean isBoiler() {
        return this == BRONZE_BOILER || this == STEEL_BOILER;
    }

    /** Machines piped with water on the sides and fluid output on the front. */
    public boolean isFluidMachine() {
        return isBoiler() || this == ELECTROLYZER;
    }

    /** Structure controllers: they only work while their multiblock is formed. */
    public boolean isMultiblock() {
        return this == INDUSTRIAL_BLAST_FURNACE || this == ORE_GRINDER
                || this == STEEL_TANK || this == LARGE_STEAM_TURBINE;
    }

    /** Interface blocks that forward capabilities into the controller. */
    public boolean isHatch() {
        return this == MULTIBLOCK_HATCH;
    }

    /** Whether this type runs on the MV tier (128 VU/t in and out). */
    public boolean isMV() {
        return inputTier.ordinal() > VoltageTier.LV.ordinal()
                || outputTier.ordinal() > VoltageTier.LV.ordinal();
    }

    /** MV processing machines run LV recipes four times faster (drawing
     * four times the VU per tick); the Electric Blast Furnace keeps its
     * designed multi-minute steel recipes. */
    public int getSpeed() {
        return isMV() && this != ELECTRIC_BLAST_FURNACE ? 4 : 1;
    }

    /** Input/output slots before the upgrade column (2 for battery boxes). */
    public int getMachineSlots() {
        if (isBoiler()) {
            return 1;
        }
        if (this == ELECTROLYZER) {
            // Fluid-only machine: tanks instead of item slots, upgrades only.
            return 0;
        }
        if (this == STEEL_TANK || this == LARGE_STEAM_TURBINE || this == MULTIBLOCK_HATCH) {
            // Fluid-only structures and the hatch carry no item slots.
            return 0;
        }
        return isGenerator() || isBatteryBox() ? 2 : 3;
    }

    /** The MFE and every MV machine carry four upgrade modules. */
    public int getUpgradeSlots() {
        if (isBoiler() || this == STEEL_TANK || this == MULTIBLOCK_HATCH) {
            return 0;
        }
        return isMV() ? 4 : 2;
    }

    /** Container index of the first upgrade slot (MFE packs upgrades
     * directly after its two battery slots). */
    public int getUpgradeSlotStart() {
        if (isBoiler()) {
            return 1;
        }
        if (this == ELECTROLYZER || this == STEEL_TANK || this == LARGE_STEAM_TURBINE
                || this == MULTIBLOCK_HATCH) {
            return 0;
        }
        return isMfe() ? 2 : 3;
    }

    /** Container size: upgrade start plus upgrade count. */
    public int getSlotCount() {
        return getUpgradeSlotStart() + getUpgradeSlots();
    }

    public boolean isUpgradeSlot(int slot) {
        return slot >= getUpgradeSlotStart() && slot < getSlotCount();
    }

    /** Machines with the Single/x8/x16/x64 batch button (furnace + MV line). */
    public boolean hasBatch() {
        return this == ELECTRIC_FURNACE || this == MV_ELECTRIC_FURNACE
                || this == MV_MACERATOR || this == MV_COMPRESSOR || this == MV_EXTRACTOR;
    }

    public boolean hasCustomRecipe() {
        return this == MACERATOR || this == EXTRACTOR || this == COMPRESSOR
                || this == MV_MACERATOR || this == MV_EXTRACTOR || this == MV_COMPRESSOR
                || this == ELECTRIC_BLAST_FURNACE || this == METAL_FORMER || this == CENTRIFUGE
                || this == INDUSTRIAL_BLAST_FURNACE || this == ORE_GRINDER;
    }

    /** Machines whose recipe depends on a GUI-selected mode (Metal Former). */
    public boolean hasFormMode() {
        return this == METAL_FORMER;
    }

    /** Fluid tanks exposed by this machine (boilers: water + steam;
     * electrolyzer: water + hydrogen + oxygen; turbine: steam in;
     * steel tank: one universal tank). */
    public int getTankCount() {
        if (isBoiler()) {
            return 2;
        }
        if (this == ELECTROLYZER) {
            return 3;
        }
        if (this == LARGE_STEAM_TURBINE || this == STEEL_TANK) {
            return 1;
        }
        return 0;
    }

    /** Static tank size; index0 is always the water tank. */
    public int getTankCapacity(int index) {
        if (index < 0 || index >= getTankCount()) {
            return 0;
        }
        if (this == STEEL_TANK) {
            // The tank grows with its structure; the shell holds a base fill
            // that validation bumps to the real volume.
            return 270_000;
        }
        if (this == LARGE_STEAM_TURBINE) {
            return 16_000;
        }
        if (this == ELECTROLYZER) {
            return index == 0 ? 4_000 : 8_000;
        }
        if (index == 0) {
            return 4_000;
        }
        return this == STEEL_BOILER ? 16_000 : 8_000;
    }
}
