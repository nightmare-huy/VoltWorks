package com.voltworks.item;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * VoltWorks Manual: opens the in-game guidebook screen. The screen itself is
 * a client class, so the common class holds zero references to it — the
 * client setup injects the opener (see VoltWorksClient). Linking this class
 * on a dedicated server must never resolve net.minecraft.client types.
 */
public final class GuideBookItem extends Item {
    private static Runnable screenOpener = () -> {
    };

    public GuideBookItem(Properties properties) {
        super(properties);
    }

    /** Client-only: called from FMLClientSetupEvent to wire the guide screen. */
    public static void setScreenOpener(Runnable opener) {
        screenOpener = opener;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) {
            screenOpener.run();
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
