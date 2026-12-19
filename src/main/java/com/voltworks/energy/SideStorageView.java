package com.voltworks.energy;

import net.minecraft.core.Direction;

/** Presents one side of a capability as a stable, side-aware VU endpoint. */
public final class SideStorageView implements IVUStorage {
    private final IVUStorage delegate;
    private final Direction side;

    public SideStorageView(IVUStorage delegate, Direction side) {
        this.delegate = delegate;
        this.side = side;
    }

    @Override
    public int getStoredVU() {
        return delegate.getStoredVU();
    }

    @Override
    public int getMaxVU() {
        return delegate.getMaxVU();
    }

    @Override
    public VoltageTier getMaxInputTier() {
        return delegate instanceof IVUSideStorage sideStorage
                ? sideStorage.getMaxInputTier(side) : delegate.getMaxInputTier();
    }

    @Override
    public VoltageTier getMaxOutputTier() {
        return delegate instanceof IVUSideStorage sideStorage
                ? sideStorage.getMaxOutputTier(side) : delegate.getMaxOutputTier();
    }

    @Override
    public boolean canReceive() {
        return delegate instanceof IVUSideStorage sideStorage ? sideStorage.canReceive(side) : delegate.canReceive();
    }

    @Override
    public boolean canExtract() {
        return delegate instanceof IVUSideStorage sideStorage ? sideStorage.canExtract(side) : delegate.canExtract();
    }

    @Override
    public int receiveVU(VoltageTier sourceTier, int maxReceive, boolean simulate) {
        return delegate instanceof IVUSideStorage sideStorage
                ? sideStorage.receiveVU(side, sourceTier, maxReceive, simulate)
                : delegate.receiveVU(sourceTier, maxReceive, simulate);
    }

    @Override
    public int extractVU(VoltageTier requestedTier, int maxExtract, boolean simulate) {
        return delegate instanceof IVUSideStorage sideStorage
                ? sideStorage.extractVU(side, requestedTier, maxExtract, simulate)
                : delegate.extractVU(requestedTier, maxExtract, simulate);
    }
}
