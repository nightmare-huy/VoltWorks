package com.voltworks.item;

import com.voltworks.block.CableBlock;
import com.voltworks.block.CableConnection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * GTNH-style wire cutters: RMB on a cable face severs or restores exactly
 * that side, letting parallel lines run side by side without shorting.
 */
public final class WireCuttersItem extends Item {
    public WireCuttersItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        if (!(level.getBlockState(context.getClickedPos()).getBlock() instanceof CableBlock)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            applyCutters(level, context.getClickedPos(), dominantAxis(context), context.getPlayer());
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /**
     * Sever/restore the dominant face under the cursor. Thin wires are hit on
     * their arms, so the axis with the largest offset from the block centre
     * identifies the intended side better than the clicked face.
     */
    public static Direction dominantAxis(UseOnContext context) {
        BlockPos pos = context.getClickedPos();
        Vec3 hit = context.getHitResult().getLocation();
        Vec3 center = Vec3.atCenterOf(pos);
        double dx = Math.abs(hit.x - center.x);
        double dy = Math.abs(hit.y - center.y);
        double dz = Math.abs(hit.z - center.z);
        if (dx >= dy && dx >= dz) {
            return hit.x >= center.x ? Direction.EAST : Direction.WEST;
        }
        if (dy >= dz) {
            return hit.y >= center.y ? Direction.UP : Direction.DOWN;
        }
        return hit.z >= center.z ? Direction.SOUTH : Direction.NORTH;
    }

    /** Toggles the link and reports the new state to the player. */
    public static boolean applyCutters(Level level, BlockPos pos, Direction direction, @Nullable Player player) {
        if (!CableBlock.toggleLink(level, pos, direction)) {
            return false;
        }
        if (player != null) {
            CableConnection state = level.getBlockState(pos)
                    .getValue(CableBlock.propertyFor(direction));
            Component message = Component.translatable(state == CableConnection.DISABLED
                    ? "message.voltworks.cable_disconnected" : "message.voltworks.cable_connected");
            if (player instanceof net.minecraft.server.level.ServerPlayer server) {
                if (server.connection != null) {
                    server.displayClientMessage(message, true);
                }
            } else {
                player.displayClientMessage(message, true);
            }
        }
        return true;
    }
}
