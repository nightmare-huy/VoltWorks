package com.voltworks.item;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.tags.BlockTags;

/**
 * Electric chainsaw: fells logs and shears through leaves quickly while
 * charged (axe-class harvesting).
 */
public final class ElectricChainsawItem extends ElectricToolItem {
    public ElectricChainsawItem(Properties properties, int capacity) {
        super(properties, capacity);
    }

    @Override
    public float getDestroySpeed(ItemStack stack, BlockState state) {
        if (!hasCharge(stack)) {
            return 1.0F;
        }
        if (state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES)) {
            return 12.0F;
        }
        if (state.is(BlockTags.MINEABLE_WITH_AXE)) {
            return 9.0F;
        }
        return 1.0F;
    }

    @Override
    public boolean isCorrectToolForDrops(BlockState state) {
        return state.is(BlockTags.MINEABLE_WITH_AXE) || state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES);
    }
}
