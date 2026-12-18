package com.voltworks.block.entity;

import com.voltworks.energy.IVUStorage;
import com.voltworks.energy.IVUSideStorage;
import com.voltworks.energy.SideStorageView;
import com.voltworks.energy.VUStorage;
import com.voltworks.energy.VoltageTier;
import com.voltworks.energy.VUCapability;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.util.LazyOptional;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

/** Common VU capability provider for Voltworks block entities. */
public abstract class VoltBlockEntity extends BlockEntity implements IVUSideStorage {
    protected final VUStorage vuStorage;
    private LazyOptional<IVUStorage> vuCapability;
    private final Map<Direction, LazyOptional<IVUStorage>> sideCapabilities = new EnumMap<>(Direction.class);

    protected VoltBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, VUStorage storage) {
        super(type, pos, state);
        this.vuStorage = storage;
        this.vuCapability = LazyOptional.of(() -> this);
    }

    @Override
    public int getStoredVU() {
        return vuStorage.getStoredVU();
    }

    @Override
    public int getMaxVU() {
        return vuStorage.getMaxVU();
    }

    @Override
    public VoltageTier getMaxInputTier() {
        return vuStorage.getMaxInputTier();
    }

    @Override
    public VoltageTier getMaxOutputTier() {
        return vuStorage.getMaxOutputTier();
    }

    @Override
    public boolean canReceive() {
        return vuStorage.canReceive();
    }

    @Override
    public boolean canExtract() {
        return vuStorage.canExtract();
    }

    @Override
    public int receiveVU(VoltageTier sourceTier, int maxReceive, boolean simulate) {
        return vuStorage.receiveVU(sourceTier, maxReceive, simulate);
    }

    @Override
    public int extractVU(VoltageTier requestedTier, int maxExtract, boolean simulate) {
        return vuStorage.extractVU(requestedTier, maxExtract, simulate);
    }

    protected boolean canReceiveFrom(Direction side) {
        return canReceive();
    }

    protected boolean canExtractFrom(Direction side) {
        return canExtract();
    }

    @Override
    public boolean canReceive(Direction side) {
        return canReceiveFrom(side) && vuStorage.canReceive();
    }

    @Override
    public boolean canExtract(Direction side) {
        return canExtractFrom(side) && vuStorage.canExtract();
    }

    @Override
    public int receiveVU(Direction side, VoltageTier sourceTier, int maxReceive, boolean simulate) {
        return canReceive(side) ? vuStorage.receiveVU(sourceTier, maxReceive, simulate) : 0;
    }

    @Override
    public int extractVU(Direction side, VoltageTier requestedTier, int maxExtract, boolean simulate) {
        return canExtract(side) ? vuStorage.extractVU(requestedTier, maxExtract, simulate) : 0;
    }

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) {
        if (capability == VUCapability.VU_STORAGE) {
            if (side == null) {
                return vuCapability.cast();
            }
            return sideCapabilities.computeIfAbsent(side, direction ->
                    LazyOptional.of(() -> (IVUStorage) new SideStorageView(this, direction))).cast();
        }
        return super.getCapability(capability, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        vuCapability.invalidate();
        sideCapabilities.values().forEach(LazyOptional::invalidate);
        sideCapabilities.clear();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        vuCapability = LazyOptional.of(() -> this);
        sideCapabilities.clear();
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        vuStorage.setStoredVU(Math.max(0, tag.getInt("StoredVU")));
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("StoredVU", vuStorage.getStoredVU());
    }

    protected void setStoredVU(int value) {
        vuStorage.setStoredVU(value);
        setChanged();
    }

    public VUStorage getVuStorage() {
        return vuStorage;
    }
}
