package com.voltworks.energy;

import java.util.Objects;

/** A small, deterministic VU buffer with packet and tier limits. */
public final class VUStorage implements IVUStorage {
    private int maxVU;
    private final VoltageTier maxInputTier;
    private final VoltageTier maxOutputTier;
    private final boolean canReceive;
    private final boolean canExtract;
    private int storedVU;

    public VUStorage(int maxVU) {
        this(maxVU, VoltageTier.LV, VoltageTier.LV, true, true);
    }

    public VUStorage(int maxVU, VoltageTier tier, boolean canReceive, boolean canExtract) {
        this(maxVU, tier, tier, canReceive, canExtract);
    }

    public VUStorage(int maxVU, VoltageTier maxInputTier, VoltageTier maxOutputTier,
                     boolean canReceive, boolean canExtract) {
        // A zero buffer is legal only for inert machines (boilers, tanks and
        // hatches carry no charge); anything that can move VU needs room.
        if (maxVU < 0 || (maxVU == 0 && (canReceive || canExtract))) {
            throw new IllegalArgumentException("Capacity must be positive");
        }
        this.maxVU = maxVU;
        this.maxInputTier = Objects.requireNonNull(maxInputTier, "maxInputTier");
        this.maxOutputTier = Objects.requireNonNull(maxOutputTier, "maxOutputTier");
        this.canReceive = canReceive;
        this.canExtract = canExtract;
    }

    @Override
    public int getStoredVU() {
        return storedVU;
    }

    @Override
    public int getMaxVU() {
        return maxVU;
    }

    @Override
    public VoltageTier getMaxInputTier() {
        return maxInputTier;
    }

    @Override
    public VoltageTier getMaxOutputTier() {
        return maxOutputTier;
    }

    @Override
    public boolean canReceive() {
        return canReceive;
    }

    @Override
    public boolean canExtract() {
        return canExtract;
    }

    @Override
    public int receiveVU(VoltageTier sourceTier, int maxReceive, boolean simulate) {
        if (!canReceive || sourceTier == null || !sourceTier.isAtMost(maxInputTier) || maxReceive <= 0) {
            return 0;
        }
        int accepted = Math.min(Math.min(maxReceive, maxInputTier.getMaxPacketVU()), maxVU - storedVU);
        if (accepted <= 0) {
            return 0;
        }
        if (!simulate) {
            storedVU += accepted;
        }
        return accepted;
    }

    @Override
    public int extractVU(VoltageTier requestedTier, int maxExtract, boolean simulate) {
        if (!canExtract || requestedTier == null || !requestedTier.isAtMost(maxOutputTier) || maxExtract <= 0) {
            return 0;
        }
        int extracted = Math.min(Math.min(maxExtract, maxOutputTier.getMaxPacketVU()), storedVU);
        if (extracted <= 0) {
            return 0;
        }
        if (!simulate) {
            storedVU -= extracted;
        }
        return extracted;
    }

    /** Internal machine consumption is independent of external extraction permission. */
    public int consumeVU(int amount) {
        if (amount <= 0) {
            return 0;
        }
        int consumed = Math.min(Math.min(amount, maxOutputTier.getMaxPacketVU()), storedVU);
        if (consumed > 0) {
            storedVU -= consumed;
        }
        return consumed;
    }

    /** Sets charge for NBT loading; values above capacity are safely clamped. */
    public void setStoredVU(int storedVU) {
        if (storedVU < 0) {
            throw new IllegalArgumentException("Stored VU cannot be negative");
        }
        this.storedVU = Math.min(storedVU, maxVU);
    }

    /**
     * Grows or shrinks the buffer (upgrade modules change machine capacity at
     * runtime). Stored charge above a reduced capacity is clamped down.
     */
    public void setCapacity(int newCapacity) {
        if (newCapacity < 0 || (newCapacity == 0 && (canReceive || canExtract))) {
            throw new IllegalArgumentException("Capacity must be positive");
        }
        this.maxVU = newCapacity;
        this.storedVU = Math.min(this.storedVU, newCapacity);
    }
}
