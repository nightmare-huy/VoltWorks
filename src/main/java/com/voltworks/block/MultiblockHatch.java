package com.voltworks.block;

import com.voltworks.machine.MachineType;
import com.voltworks.machine.MultiblockHatchBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Interface block of a multiblock: forwards VU and fluid capabilities into
 * the controller while the structure stands. */
public final class MultiblockHatch extends MachineBlock {
    public MultiblockHatch(Properties properties) {
        super(MachineType.MULTIBLOCK_HATCH, properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MultiblockHatchBlockEntity(pos, state);
    }

    @Override
    public net.minecraft.world.InteractionResult use(BlockState state, Level level, BlockPos pos,
                                                     net.minecraft.world.entity.player.Player player,
                                                     net.minecraft.world.InteractionHand hand,
                                                     net.minecraft.world.phys.BlockHitResult hit) {
        // Hatches are pure interface blocks: the wrench configures faces,
        // everything else would just show an empty machine window.
        if (player.getItemInHand(hand).getItem() instanceof com.voltworks.item.WrenchItem wrench) {
            return wrench.useOn(new net.minecraft.world.item.context.UseOnContext(
                    level, player, hand, player.getItemInHand(hand), hit));
        }
        return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
    }
}
