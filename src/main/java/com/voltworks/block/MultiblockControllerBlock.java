package com.voltworks.block;

import com.voltworks.machine.MachineType;
import com.voltworks.machine.MultiblockControllerBlockEntity;
import com.voltworks.machine.MultiblockControllerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Front block of a multiblock structure; owns the validation and the work
 * tick of the whole assembly. */
public final class MultiblockControllerBlock extends MachineBlock {
    public MultiblockControllerBlock(MachineType machineType, Properties properties) {
        super(machineType, properties);
        if (!machineType.isMultiblock()) {
            throw new IllegalArgumentException("Controller block for non-multiblock type " + machineType);
        }
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MultiblockControllerBlockEntity(pos, state);
    }

    @Override
    public net.minecraft.world.InteractionResult use(BlockState state, Level level, BlockPos pos,
                                                     net.minecraft.world.entity.player.Player player,
                                                     net.minecraft.world.InteractionHand hand,
                                                     net.minecraft.world.phys.BlockHitResult hit) {
        // Sneaking right-click projects the ten-second structure hologram;
        // the wrench keeps its own shift behaviour, so it goes first.
        if (!(player.getItemInHand(hand).getItem() instanceof com.voltworks.item.WrenchItem)
                && player.isShiftKeyDown()) {
            if (!level.isClientSide && level.getBlockEntity(pos)
                    instanceof MultiblockControllerBlockEntity controller) {
                controller.startHologram();
            }
            return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
        }
        return super.use(state, level, pos, player, hand, hit);
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block,
                                BlockPos fromPos, boolean isMoving) {
        super.neighborChanged(state, level, pos, block, fromPos, isMoving);
        // A part next to the controller changed: rescan on the next tick.
        if (level.getBlockEntity(pos) instanceof MultiblockControllerBlockEntity controller) {
            controller.scheduleValidation();
        }
    }
}
