package com.voltworks.item;

import com.voltworks.registration.Registration;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

public final class TreeTapItem extends Item {
    public TreeTapItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Block block = level.getBlockState(pos).getBlock();
        Player player = context.getPlayer();
        if (block != Registration.GELWOOD_LOG.get() || player == null) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide && level.random.nextFloat() < 0.7F) {
            Block.popResource(level, pos, new ItemStack(Registration.STICKY_RESIN.get()));
            context.getItemInHand().hurtAndBreak(1, player,
                    broken -> broken.broadcastBreakEvent(context.getHand()));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
