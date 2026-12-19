package com.voltworks.item;

import com.voltworks.block.MachineBlock;
import com.voltworks.machine.MachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Rubber soft mallet: RMB puts a machine on Suspend — it stops working and
 * draws no energy until toggled back.
 */
public final class SoftMalletItem extends Item {
    public SoftMalletItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (!(level.getBlockState(pos).getBlock() instanceof MachineBlock)
                || !(level.getBlockEntity(pos) instanceof MachineBlockEntity machine)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            applyMallet(machine, context.getPlayer());
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Toggles Suspend and reports the new state. */
    public static boolean applyMallet(MachineBlockEntity machine, @Nullable Player player) {
        boolean suspended = machine.setSuspended(!machine.isSuspended());
        if (player != null) {
            Component message = Component.translatable(suspended
                    ? "message.voltworks.suspend_on" : "message.voltworks.suspend_off");
            if (player instanceof net.minecraft.server.level.ServerPlayer server) {
                if (server.connection != null) {
                    server.displayClientMessage(message, true);
                }
            } else {
                player.displayClientMessage(message, true);
            }
        }
        return suspended;
    }
}
