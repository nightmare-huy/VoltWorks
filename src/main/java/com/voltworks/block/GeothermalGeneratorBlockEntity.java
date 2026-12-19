package com.voltworks.block;

import com.voltworks.block.entity.VoltBlockEntity;
import com.voltworks.energy.VUStorage;
import com.voltworks.energy.VoltageTier;
import com.voltworks.registration.Registration;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import net.minecraftforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

/**
 * Lava tank plus VU buffer. Consumes1mB of lava per tick to generate
 *25 VU/t (inside the specified20-30 band) until the buffer is full.
 */
public final class GeothermalGeneratorBlockEntity extends VoltBlockEntity {
    private static final int GENERATE_PER_TICK = 25;
    private static final int LAVA_MB_PER_TICK = 1;
    private static final int BUFFER = 8_000;
    private static final int TANK_CAPACITY = 4_000;

    private final FluidTank tank = new FluidTank(TANK_CAPACITY) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }

        @Override
        public boolean isFluidValid(FluidStack stack) {
            return stack != null && stack.getFluid() == Fluids.LAVA;
        }
    };
    private LazyOptional<IFluidHandler> fluidCapability;

    public GeothermalGeneratorBlockEntity(BlockPos pos, BlockState state) {
        super(Registration.GEOTHERMAL_BLOCK_ENTITY.get(), pos, state,
                new VUStorage(BUFFER, VoltageTier.MV, VoltageTier.MV, false, true));
        this.fluidCapability = LazyOptional.of(() -> tank);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, GeothermalGeneratorBlockEntity self) {
        if (self.getStoredVU() >= self.getMaxVU()) {
            return;
        }
        if (self.tank.getFluidAmount() < LAVA_MB_PER_TICK) {
            return;
        }
        self.tank.drain(LAVA_MB_PER_TICK, IFluidHandler.FluidAction.EXECUTE);
        self.setStoredVU(self.getStoredVU() + GENERATE_PER_TICK);
    }

    /** Fills the lava tank; returns the amount actually accepted. */
    public int fillLava(int millibuckets) {
        int accepted = tank.fill(new FluidStack(Fluids.LAVA, millibuckets), IFluidHandler.FluidAction.EXECUTE);
        if (accepted > 0) {
            setChanged();
        }
        return accepted;
    }

    public FluidTank getTank() {
        return tank;
    }

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) {
        if (capability == ForgeCapabilities.FLUID_HANDLER) {
            return fluidCapability.cast();
        }
        return super.getCapability(capability, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        fluidCapability.invalidate();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        fluidCapability = LazyOptional.of(() -> tank);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        tank.readFromNBT(tag.getCompound("Tank"));
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Tank", tank.writeToNBT(new CompoundTag()));
    }
}
