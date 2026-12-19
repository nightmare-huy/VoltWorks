package com.voltworks.energy;

/**
 * Voltworks' own energy contract. It deliberately does not extend Forge Energy.
 * Implementations may additionally expose side-aware behaviour through their
 * block-entity capability wrapper.
 */
public interface IVUStorage {
    int getStoredVU();

    int getMaxVU();

    VoltageTier getMaxInputTier();

    VoltageTier getMaxOutputTier();

    boolean canReceive();

    boolean canExtract();

    /**
     * Receives up to {@code maxReceive} VU. A source tier above the storage's
     * input tier is rejected before any energy is moved.
     *
     * @return the amount actually accepted
     */
    int receiveVU(VoltageTier sourceTier, int maxReceive, boolean simulate);

    /**
     * Extracts up to {@code maxExtract} VU, limited by the output tier.
     *
     * @return the amount actually removed
     */
    int extractVU(VoltageTier requestedTier, int maxExtract, boolean simulate);

    default int receiveVU(int maxReceive, boolean simulate) {
        return receiveVU(getMaxInputTier(), maxReceive, simulate);
    }

    default int extractVU(int maxExtract, boolean simulate) {
        return extractVU(getMaxOutputTier(), maxExtract, simulate);
    }

    default int getMaxInput() {
        return getMaxInputTier().getMaxPacketVU();
    }

    default int getMaxOutput() {
        return getMaxOutputTier().getMaxPacketVU();
    }

    default boolean isEmpty() {
        return getStoredVU() <= 0;
    }

    default boolean isFull() {
        return getStoredVU() >= getMaxVU();
    }
}
