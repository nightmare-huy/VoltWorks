package com.voltworks.item;

import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.tags.BlockTags;

import java.util.List;

/**
 * Electric mining drill: mines stone and soil like a pickaxe + shovel while
 * charged. The diamond drill cycles modes with Shift+RMB:
 * Normal / Speed / Big Holes (3x3, see {@link ElectricToolEvents}).
 */
public class MiningDrillItem extends ElectricToolItem {
    public enum Mode {
        NORMAL,
        SPEED,
        BIG_HOLES
    }

    private static final String MODE_TAG = "DrillMode";
    private final boolean diamond;

    public MiningDrillItem(Properties properties, int capacity, boolean diamond) {
        super(properties, capacity);
        this.diamond = diamond;
    }

    public boolean isDiamond() {
        return diamond;
    }

    public Mode getMode(ItemStack stack) {
        if (!diamond || stack.isEmpty() || !stack.hasTag()) {
            return Mode.NORMAL;
        }
        byte value = stack.getOrCreateTag().getByte(MODE_TAG);
        Mode[] modes = Mode.values();
        return value >= 0 && value < modes.length ? modes[value] : Mode.NORMAL;
    }

    public Mode cycleMode(ItemStack stack, Player player) {
        if (!diamond) {
            return Mode.NORMAL;
        }
        Mode[] modes = Mode.values();
        Mode next = modes[(getMode(stack).ordinal() + 1) % modes.length];
        stack.getOrCreateTag().putByte(MODE_TAG, (byte) next.ordinal());
        if (player != null) {
            Component message = Component.translatable("message.voltworks.drill_mode", modeName(next));
            if (player instanceof net.minecraft.server.level.ServerPlayer server) {
                if (server.connection != null) {
                    server.displayClientMessage(message, true);
                }
            } else {
                player.displayClientMessage(message, true);
            }
        }
        return next;
    }

    /** Big Holes mode of the diamond drill (horizontal3x3 breaks). */
    public boolean isBigModeActive(ItemStack stack) {
        return diamond && getMode(stack) == Mode.BIG_HOLES;
    }

    private static Component modeName(Mode mode) {
        return Component.translatable(switch (mode) {
            case NORMAL -> "message.voltworks.mode_normal";
            case SPEED -> "message.voltworks.mode_speed";
            case BIG_HOLES -> "message.voltworks.mode_big";
        });
    }

    @Override
    public float getDestroySpeed(ItemStack stack, BlockState state) {
        if (!hasCharge(stack)) {
            return 1.0F;
        }
        if (state.is(BlockTags.MINEABLE_WITH_PICKAXE)) {
            if (!diamond) {
                return 8.0F;
            }
            return switch (getMode(stack)) {
                case SPEED -> 14.0F;
                case BIG_HOLES -> 8.0F;
                case NORMAL -> 10.0F;
            };
        }
        if (state.is(BlockTags.MINEABLE_WITH_SHOVEL)) {
            return 6.0F;
        }
        return 1.0F;
    }

    @Override
    public boolean isCorrectToolForDrops(BlockState state) {
        return state.is(BlockTags.MINEABLE_WITH_PICKAXE) || state.is(BlockTags.MINEABLE_WITH_SHOVEL);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (diamond && player.isShiftKeyDown()) {
            if (!level.isClientSide) {
                cycleMode(stack, player);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (diamond && context.getPlayer() != null && context.getPlayer().isShiftKeyDown()) {
            if (!context.getLevel().isClientSide) {
                cycleMode(context.getItemInHand(), context.getPlayer());
            }
            return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
        }
        return InteractionResult.PASS;
    }

    @Override
    protected void appendModeTooltip(ItemStack stack, List<Component> tooltip) {
        if (diamond) {
            tooltip.add(Component.translatable("tooltip.voltworks.mode", modeName(getMode(stack))));
        }
    }

    /** Horizontal directions used by Big Holes mode. */
    public static Direction[] horizontal() {
        return new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};
    }
}
