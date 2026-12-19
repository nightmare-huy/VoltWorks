package com.voltworks.item;

import com.voltworks.registration.Registration;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Handheld ore scanner: RMB scans the chunk under the player's feet for
 * valuable ores and reports density plus the richest entries in chat.
 * Costs100 VU per scan.
 */
public final class OreScannerItem extends ElectricToolItem {
    public static final int SCAN_COST = 100;

    public OreScannerItem(Properties properties, int capacity) {
        super(properties, capacity);
    }

    /** Valuable ores reported by the scanner (vanilla + Voltworks tin). */

    private static Set<Block> oreBlocks() {
        return Set.of(
                net.minecraft.world.level.block.Blocks.COAL_ORE,
                net.minecraft.world.level.block.Blocks.DEEPSLATE_COAL_ORE,
                net.minecraft.world.level.block.Blocks.IRON_ORE,
                net.minecraft.world.level.block.Blocks.DEEPSLATE_IRON_ORE,
                net.minecraft.world.level.block.Blocks.COPPER_ORE,
                net.minecraft.world.level.block.Blocks.DEEPSLATE_COPPER_ORE,
                net.minecraft.world.level.block.Blocks.GOLD_ORE,
                net.minecraft.world.level.block.Blocks.DEEPSLATE_GOLD_ORE,
                net.minecraft.world.level.block.Blocks.REDSTONE_ORE,
                net.minecraft.world.level.block.Blocks.DEEPSLATE_REDSTONE_ORE,
                net.minecraft.world.level.block.Blocks.EMERALD_ORE,
                net.minecraft.world.level.block.Blocks.DEEPSLATE_EMERALD_ORE,
                net.minecraft.world.level.block.Blocks.LAPIS_ORE,
                net.minecraft.world.level.block.Blocks.DEEPSLATE_LAPIS_ORE,
                net.minecraft.world.level.block.Blocks.DIAMOND_ORE,
                net.minecraft.world.level.block.Blocks.DEEPSLATE_DIAMOND_ORE,
                Registration.TIN_ORE.get(),
                Registration.DEEPSLATE_TIN_ORE.get());
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) {
            return InteractionResultHolder.sidedSuccess(stack, true);
        }
        if (VUItemCharge.extract(stack, SCAN_COST, true) < SCAN_COST) {
            report(player, Component.translatable("message.voltworks.scan_no_charge"));
            return InteractionResultHolder.success(stack);
        }
        VUItemCharge.extract(stack, SCAN_COST, false);
        Map<String, Integer> counts = scanChunk(level, player.blockPosition());
        int total = OreScanReport.total(counts);
        if (total == 0) {
            report(player, Component.translatable("message.voltworks.scan_empty"));
        } else {
            List<String> top = OreScanReport.summarize(counts, 6);
            report(player, Component.translatable("message.voltworks.scan_result",
                    String.join(", ", top), total));
        }
        return InteractionResultHolder.success(stack);
    }

    private static void report(Player player, Component message) {
        if (player instanceof net.minecraft.server.level.ServerPlayer server) {
            if (server.connection != null) {
                server.displayClientMessage(message, true);
            }
        } else {
            player.displayClientMessage(message, true);
        }
    }

    /** Counts ore blocks in the chunk column around {@code feet}. */
    public static Map<String, Integer> scanChunk(Level level, BlockPos feet) {
        Set<Block> ores = oreBlocks();
        ChunkPos chunk = new ChunkPos(feet);
        Map<String, Integer> counts = new HashMap<>();
        int minX = chunk.getMinBlockX();
        int minZ = chunk.getMinBlockZ();
        for (int x = minX; x < minX + 16; x++) {
            for (int z = minZ; z < minZ + 16; z++) {
                for (int y = level.getMinBuildHeight(); y < level.getMaxBuildHeight(); y++) {
                    BlockState state = level.getBlockState(new BlockPos(x, y, z));
                    if (!state.isAir() && ores.contains(state.getBlock())) {
                        counts.merge(idOf(state.getBlock()), 1, Integer::sum);
                    }
                }
            }
        }
        return counts;
    }

    private static String idOf(Block block) {
        ResourceLocation id = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(block);
        return id != null ? id.toString() : String.valueOf(block);
    }
}
