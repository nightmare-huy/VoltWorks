package com.voltworks.item;

import com.voltworks.block.MachineBlock;
import com.voltworks.energy.SideMode;
import com.voltworks.machine.MachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Configuration wrench:
 * <ul>
 *   <li>RMB on a machine face cycles Input -> Output -> Disabled;</li>
 *   <li>RMB on a BatBox face moves its single output port there;</li>
 *   <li>Shift+RMB toggles auto-eject of finished items.</li>
 * </ul>
 * The core logic is static so the Electric Multi-Tool can reuse it.
 */
public final class WrenchItem extends Item {
    public WrenchItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof MachineBlock) || !(level.getBlockEntity(pos) instanceof MachineBlockEntity)) {
            return InteractionResult.PASS;
        }
        Player player = context.getPlayer();
        boolean shift = player != null && player.isShiftKeyDown();
        if (!level.isClientSide) {
            applyWrench(level, pos, context.getClickedFace(), player, shift);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Applies the wrench action; shared with the Electric Multi-Tool. */
    public static boolean applyWrench(Level level, BlockPos pos, Direction face,
                                      @Nullable Player player, boolean shift) {
        if (!(level.getBlockState(pos).getBlock() instanceof MachineBlock)
                || !(level.getBlockEntity(pos) instanceof MachineBlockEntity machine)) {
            return false;
        }
        if (shift) {
            boolean enabled = machine.toggleAutoEject();
            playerDisplay(player, Component.translatable(enabled
                    ? "message.voltworks.autoreject_on" : "message.voltworks.autoreject_off"));
            return true;
        }
        if (machine.getMachineType().isBatteryBox()) {
            machine.setOutputFace(face);
            playerDisplay(player, Component.translatable("message.voltworks.output_moved", face.getName()));
        } else {
            SideMode mode = machine.cycleSideMode(face);
            playerDisplay(player, Component.translatable("message.voltworks.side_mode",
                    face.getName(), sideName(mode)));
        }
        return true;
    }

    private static Component sideName(SideMode mode) {
        return Component.translatable(switch (mode) {
            case INPUT -> "message.voltworks.side_input";
            case OUTPUT -> "message.voltworks.side_output";
            case DISABLED -> "message.voltworks.side_disabled";
        });
    }

    private static void playerDisplay(@Nullable Player player, Component message) {
        if (player instanceof net.minecraft.server.level.ServerPlayer server) {
            // GameTest mock players have no network connection.
            if (server.connection != null) {
                server.displayClientMessage(message, true);
            }
        } else if (player != null) {
            player.displayClientMessage(message, true);
        }
    }
}
