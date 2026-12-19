package com.voltworks.machine;

import com.voltworks.energy.SideMode;
import com.voltworks.energy.VoltageTier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

/**
 * Interface block of a multiblock. While its controller reports a formed
 * structure the hatch forwards VU and fluid capabilities into the assembly,
 * gated by its own per-face side modes; unlinked it exposes nothing.
 */
public final class MultiblockHatchBlockEntity extends MachineBlockEntity {
    @Nullable
    private BlockPos controller;

    public MultiblockHatchBlockEntity(BlockPos pos, BlockState state) {
        super(pos, state, com.voltworks.registration.Registration.MULTIBLOCK_HATCH_BLOCK_ENTITY.get());
        if (!getMachineType().isHatch()) {
            throw new IllegalArgumentException("Hatch placed for type " + getMachineType());
        }
    }

    public void linkController(BlockPos controllerPos) {
        this.controller = controllerPos.immutable();
    }

    public void unlinkController() {
        this.controller = null;
    }

    @Nullable
    private MultiblockControllerBlockEntity controllerEntity() {
        if (controller == null || level == null) {
            return null;
        }
        if (!(level.getBlockEntity(controller) instanceof MultiblockControllerBlockEntity found)) {
            return null;
        }
        return found.isFormed() ? found : null;
    }

    // --- VU: forwarded into the controller while the structure stands. ---

    @Override
    public boolean canReceive() {
        return controllerEntity() != null;
    }

    @Override
    public boolean canExtract() {
        return controllerEntity() != null;
    }

    @Override
    public boolean canReceive(Direction side) {
        MultiblockControllerBlockEntity target = controllerEntity();
        return target != null && (side == null || getSideMode(side) == SideMode.INPUT)
                && target.getVuStorage().canReceive();
    }

    @Override
    public boolean canExtract(Direction side) {
        MultiblockControllerBlockEntity target = controllerEntity();
        return target != null && (side == null || getSideMode(side) == SideMode.OUTPUT)
                && target.getVuStorage().canExtract();
    }

    @Override
    public int receiveVU(Direction side, VoltageTier sourceTier, int maxReceive, boolean simulate) {
        return canReceive(side)
                ? controllerEntity().getVuStorage().receiveVU(sourceTier, maxReceive, simulate)
                : 0;
    }

    @Override
    public int extractVU(Direction side, VoltageTier requestedTier, int maxExtract, boolean simulate) {
        return canExtract(side)
                ? controllerEntity().getVuStorage().extractVU(requestedTier, maxExtract, simulate)
                : 0;
    }

    // --- Fluids: the controller's tanks, gated by this hatch's face. ---

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) {
        if (capability == net.minecraftforge.common.capabilities.ForgeCapabilities.FLUID_HANDLER) {
            if (side == null) {
                return hatchFluid.cast();
            }
            return sideFluidCapabilities.computeIfAbsent(side, direction ->
                    LazyOptional.of(() -> new HatchFluid(direction))).cast();
        }
        return super.getCapability(capability, side);
    }

    private LazyOptional<IFluidHandler> hatchFluid = LazyOptional.of(() -> new HatchFluid(null));
    private final java.util.Map<Direction, LazyOptional<IFluidHandler>> sideFluidCapabilities =
            new java.util.EnumMap<>(Direction.class);

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        hatchFluid.invalidate();
        sideFluidCapabilities.values().forEach(LazyOptional::invalidate);
        sideFluidCapabilities.clear();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        hatchFluid = LazyOptional.of(() -> new HatchFluid(null));
        sideFluidCapabilities.clear();
    }

    private final class HatchFluid implements IFluidHandler {
        @Nullable
        private final Direction side;

        HatchFluid(@Nullable Direction side) {
            this.side = side;
        }

        @Nullable
        private MultiblockControllerBlockEntity target(boolean forFill) {
            MultiblockControllerBlockEntity found = controllerEntity();
            if (found == null || side == null) {
                return found;
            }
            SideMode mode = getSideMode(side);
            if (forFill ? mode != SideMode.INPUT : mode != SideMode.OUTPUT) {
                return null;
            }
            return found;
        }

        @Override
        public int getTanks() {
            MultiblockControllerBlockEntity found = controllerEntity();
            return found == null ? 0 : found.getTankCount();
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            MultiblockControllerBlockEntity found = controllerEntity();
            return found == null ? FluidStack.EMPTY : found.tankFluid(tank);
        }

        @Override
        public int getTankCapacity(int tank) {
            MultiblockControllerBlockEntity found = controllerEntity();
            return found == null ? 0 : found.tankCapacity(tank);
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            MultiblockControllerBlockEntity found = controllerEntity();
            return found != null && found.tankAccepts(tank, stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            MultiblockControllerBlockEntity found = target(true);
            return found == null ? 0 : found.fillFromHatch(resource, action);
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            MultiblockControllerBlockEntity found = target(false);
            return found == null ? FluidStack.EMPTY : found.drainFromHatch(resource, action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            MultiblockControllerBlockEntity found = target(false);
            return found == null ? FluidStack.EMPTY : found.drainFromHatch(maxDrain, action);
        }
    }

    @Override
    public void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (controller != null) {
            tag.putLong("Controller", controller.asLong());
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        controller = tag.contains("Controller")
                ? BlockPos.of(tag.getLong("Controller"))
                : null;
    }
}
