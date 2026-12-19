package com.voltworks.item;

import com.voltworks.block.MachineBlock;
import com.voltworks.machine.MachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

public final class WrenchItem extends Item {
    public WrenchItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof MachineBlock) || !(level.getBlockEntity(pos) instanceof MachineBlockEntity machine)) {
            return InteractionResult.PASS;
        }
        if (context.getPlayer() != null && context.getPlayer().isShiftKeyDown()) {
            if (!level.isClientSide) {
                Block.popResource(level, pos, new ItemStack(state.getBlock()));
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        Direction next = facing.getClockWise();
        if (!level.isClientSide) {
            level.setBlock(pos, state.setValue(BlockStateProperties.HORIZONTAL_FACING, next), 3);
            machine.setChanged();
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
