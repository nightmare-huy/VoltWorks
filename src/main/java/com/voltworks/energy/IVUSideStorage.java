package com.voltworks.energy;

import net.minecraft.core.Direction;

/** Optional side-aware extension used by cables and block entities. */
public interface IVUSideStorage extends IVUStorage {
    default boolean canReceive(Direction side) {
        return canReceive();
    }

    default boolean canExtract(Direction side) {
        return canExtract();
    }

    default int receiveVU(Direction side, VoltageTier sourceTier, int maxReceive, boolean simulate) {
        return canReceive(side) ? receiveVU(sourceTier, maxReceive, simulate) : 0;
    }

    default int extractVU(Direction side, VoltageTier requestedTier, int maxExtract, boolean simulate) {
        return canExtract(side) ? extractVU(requestedTier, maxExtract, simulate) : 0;
    }

    /** Input tier cap for one side (transformers differ per face). */
    default VoltageTier getMaxInputTier(Direction side) {
        return getMaxInputTier();
    }

    /** Output tier cap for one side (transformers differ per face). */
    default VoltageTier getMaxOutputTier(Direction side) {
        return getMaxOutputTier();
    }
}
