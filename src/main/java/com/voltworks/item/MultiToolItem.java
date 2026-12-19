package com.voltworks.item;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * Universal electric multi-tool. Shift+RMB in the air cycles
 * Drill -> Saw -> Wrench -> Cutters with an actionbar readout; the active
 * mode decides what RMB on a block does.
 */
public final class MultiToolItem extends ElectricToolItem {
    public enum Mode {
        DRILL,
        SAW,
        WRENCH,
        CUTTERS
    }

    private static final String MODE_TAG = "ToolMode";

    public MultiToolItem(Properties properties, int capacity) {
        super(properties, capacity);
    }

    public Mode getMode(ItemStack stack) {
        if (stack.isEmpty() || !stack.hasTag()) {
            return Mode.DRILL;
        }
        byte value = stack.getOrCreateTag().getByte(MODE_TAG);
        Mode[] modes = Mode.values();
        return value >= 0 && value < modes.length ? modes[value] : Mode.DRILL;
    }

    public Mode cycleMode(ItemStack stack, Player player) {
        Mode[] modes = Mode.values();
        Mode next = modes[(getMode(stack).ordinal() + 1) % modes.length];
        stack.getOrCreateTag().putByte(MODE_TAG, (byte) next.ordinal());
        if (player != null) {
            Component message = Component.translatable("message.voltworks.multitool_mode", modeName(next));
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

    private static Component modeName(Mode mode) {
        return Component.translatable(switch (mode) {
            case DRILL -> "message.voltworks.mode_drill";
            case SAW -> "message.voltworks.mode_saw";
            case WRENCH -> "message.voltworks.mode_wrench";
            case CUTTERS -> "message.voltworks.mode_cutters";
        });
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide) {
                cycleMode(stack, player);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        ItemStack stack = context.getItemInHand();
        boolean shift = player != null && player.isShiftKeyDown();
        Mode mode = getMode(stack);
        if (mode == Mode.WRENCH) {
            if (!level.isClientSide) {
                WrenchItem.applyWrench(level, context.getClickedPos(), context.getClickedFace(), player, shift);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (mode == Mode.CUTTERS) {
            if (level.getBlockState(context.getClickedPos())
                    .getBlock() instanceof com.voltworks.block.CableBlock) {
                if (!level.isClientSide) {
                    WireCuttersItem.applyCutters(level, context.getClickedPos(),
                            WireCuttersItem.dominantAxis(context), player);
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            return InteractionResult.PASS;
        }
        return InteractionResult.PASS;
    }

    @Override
    public float getDestroySpeed(ItemStack stack, BlockState state) {
        if (!hasCharge(stack)) {
            return 1.0F;
        }
        Mode mode = getMode(stack);
        if (mode == Mode.DRILL) {
            if (state.is(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE)) {
                return 8.0F;
            }
            if (state.is(net.minecraft.tags.BlockTags.MINEABLE_WITH_SHOVEL)) {
                return 6.0F;
            }
            return 1.0F;
        }
        if (mode == Mode.SAW) {
            if (state.is(net.minecraft.tags.BlockTags.LOGS) || state.is(net.minecraft.tags.BlockTags.LEAVES)) {
                return 12.0F;
            }
            if (state.is(net.minecraft.tags.BlockTags.MINEABLE_WITH_AXE)) {
                return 9.0F;
            }
        }
        return 1.0F;
    }

    @Override
    public boolean isCorrectToolForDrops(BlockState state) {
        return state.is(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE)
                || state.is(net.minecraft.tags.BlockTags.MINEABLE_WITH_SHOVEL)
                || state.is(net.minecraft.tags.BlockTags.MINEABLE_WITH_AXE);
    }

    @Override
    protected void appendModeTooltip(ItemStack stack, List<Component> tooltip) {
        tooltip.add(Component.translatable("tooltip.voltworks.mode", modeName(getMode(stack))));
    }
}
