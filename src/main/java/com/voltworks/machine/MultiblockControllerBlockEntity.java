package com.voltworks.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.jetbrains.annotations.Nullable;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Controller brain of a multiblock: the box scan, hatch linking and the
 * per-structure work all live in the shared machine tick, while this class
 * pins down the geometry each structure expects.
 */
public final class MultiblockControllerBlockEntity extends MachineBlockEntity {
    public MultiblockControllerBlockEntity(BlockPos pos, BlockState state) {
        super(pos, state, com.voltworks.registration.Registration.MULTIBLOCK_CONTROLLER_BLOCK_ENTITY.get());
        if (!getMachineType().isMultiblock()) {
            throw new IllegalArgumentException(
                    "Multiblock controller placed for non-multiblock type " + getMachineType());
        }
    }

    @Override
    public <T> net.minecraftforge.common.util.LazyOptional<T> getCapability(
            net.minecraftforge.common.capabilities.Capability<T> capability,
            @Nullable Direction side) {
        // Controllers are dumb: cables and pipes must attach to hatches.
        if (capability == com.voltworks.energy.VUCapability.VU_STORAGE
                || capability == net.minecraftforge.common.capabilities.ForgeCapabilities.FLUID_HANDLER) {
            return net.minecraftforge.common.util.LazyOptional.empty();
        }
        return super.getCapability(capability, side);
    }

    @Override
    protected StructureSpec structureSpec() {
        return switch (getMachineType()) {
            //3x3 footprint, four tall, two hatches at minimum (in and out).
            case INDUSTRIAL_BLAST_FURNACE -> StructureSpec.fixed(3, 4, 3, 2);
            case ORE_GRINDER -> StructureSpec.fixed(3, 3, 3, 2);
            case LARGE_STEAM_TURBINE -> StructureSpec.fixed(3, 5, 3, 1);
            case STEEL_TANK -> StructureSpec.variableHeight(3, 3, 7, 3, 1);
            default -> throw new IllegalStateException("No structure for " + getMachineType());
        };
    }
}
