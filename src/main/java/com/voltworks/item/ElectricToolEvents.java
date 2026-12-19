package com.voltworks.item;

import com.voltworks.energy.IVUStorage;
import com.voltworks.energy.VoltageTier;
import com.voltworks.energy.VUCapability;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.tags.BlockTags;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Server-side hooks for electric tools: charge gating on block breaks, the
 * diamond drill's Big Holes pattern, and BatPack charging of held tools.
 */
public final class ElectricToolEvents {
    private ElectricToolEvents() {
    }

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        Player player = event.getPlayer();
        if (player == null || player.level().isClientSide) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof ElectricToolItem)) {
            stack = player.getOffhandItem();
            if (!(stack.getItem() instanceof ElectricToolItem)) {
                return;
            }
        }
        ElectricToolItem tool = (ElectricToolItem) stack.getItem();
        if (tool.spendCharge(stack, 1) < 1) {
            // A dead tool cannot break blocks at all.
            event.setCanceled(true);
            return;
        }
        if (stack.getItem() instanceof MiningDrillItem drill && drill.isBigModeActive(stack)) {
            breakHorizontalNeighbours((Level) event.getLevel(), event.getPos(), stack, tool.getCapacity());
        }
    }

    /** Big Holes: breaks the8 horizontal neighbours that pickaxe/shovel mining covers. */
    private static void breakHorizontalNeighbours(Level level, BlockPos pos, ItemStack stack, int capacity) {
        for (Direction direction : MiningDrillItem.horizontal()) {
            BlockPos neighbour = pos.relative(direction);
            BlockState state = level.getBlockState(neighbour);
            if (state.isAir()) {
                continue;
            }
            boolean mineable = state.is(BlockTags.MINEABLE_WITH_PICKAXE) || state.is(BlockTags.MINEABLE_WITH_SHOVEL);
            if (!mineable || state.getDestroySpeed(level, neighbour) < 0.0F) {
                continue;
            }
            if (VUItemCharge.extract(stack, 1, true) < 1) {
                return;
            }
            VUItemCharge.extract(stack, 1, false);
            level.destroyBlock(neighbour, true, null);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.level().isClientSide) {
            return;
        }
        Player player = event.player;
        ItemStack pack = player.getItemBySlot(EquipmentSlot.CHEST);
        if (!(pack.getItem() instanceof BatPackItem)) {
            return;
        }
        chargeFromPack(pack, player.getMainHandItem());
        chargeFromPack(pack, player.getOffhandItem());
    }

    /** Feeds up to one LV packet from the BatPack into a held chargeable item. */
    private static void chargeFromPack(ItemStack pack, ItemStack held) {
        if (held.isEmpty() || held == pack) {
            return;
        }
        LazyOptional<IVUStorage> source = pack.getCapability(VUCapability.VU_STORAGE, null);
        LazyOptional<IVUStorage> target = held.getCapability(VUCapability.VU_STORAGE, null);
        if (!source.isPresent() || !target.isPresent()) {
            return;
        }
        IVUStorage src = source.orElseThrow(() -> new IllegalStateException("Empty BatPack"));
        IVUStorage dst = target.orElseThrow(() -> new IllegalStateException("Empty tool"));
        int available = src.extractVU(VoltageTier.LV, 32, true);
        if (available <= 0) {
            return;
        }
        int accepted = dst.receiveVU(VoltageTier.LV, available, true);
        if (accepted <= 0) {
            return;
        }
        int extracted = src.extractVU(VoltageTier.LV, accepted, false);
        if (extracted > 0) {
            dst.receiveVU(VoltageTier.LV, extracted, false);
        }
    }
}
