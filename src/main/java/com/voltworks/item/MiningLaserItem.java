package com.voltworks.item;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Mining Laser: a VU-powered zapper that shatters the block it is pointed
 * at in one shot. The energy price scales with block hardness and is spent
 * through the shared block-break hook, so an empty laser mines nothing.
 */
public final class MiningLaserItem extends ElectricToolItem {
    public MiningLaserItem(Properties properties, int capacity) {
        super(properties, capacity);
    }

    /** Energy one zap costs: a flat beam fee plus the block's hardness. */
    public int zapCost(BlockState state, Level level, BlockPos pos) {
        float hardness = state.getDestroySpeed(level, pos);
        if (hardness < 0.0F) {
            return Integer.MAX_VALUE;
        }
        return 4 + Math.round(hardness * 8.0F);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (state.isAir()) {
            return InteractionResult.PASS;
        }
        Player player = context.getPlayer();
        int cost = zapCost(state, level, pos);
        if (cost == Integer.MAX_VALUE || getCharge(context.getItemInHand()) < cost) {
            return InteractionResult.FAIL;
        }
        // The break event performs the actual charge transfer.
        level.destroyBlock(pos, true, player);
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        // A charged shot adds a plasma hit on top of the base damage.
        if (spendCharge(stack, 10) < 10 || !target.isAlive()) {
            return false;
        }
        net.minecraft.world.damagesource.DamageSource source = attacker instanceof Player player
                ? player.damageSources().playerAttack(player)
                : attacker.damageSources().generic();
        target.hurt(source, 6.0F);
        return true;
    }
}
