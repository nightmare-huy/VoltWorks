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
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.WeakHashMap;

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
        if (tool instanceof MiningLaserItem laser) {
            Level level = (Level) event.getLevel();
            int cost = laser.zapCost(event.getState(), level, event.getPos());
            if (cost == Integer.MAX_VALUE || !level.mayInteract(player, event.getPos())
                    || laser.spendCharge(stack, cost) < cost) {
                event.setCanceled(true);
            }
            return;
        }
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
        if (pack.getItem() instanceof BatPackItem) {
            chargeFromPack(pack, player.getMainHandItem());
            chargeFromPack(pack, player.getOffhandItem());
            return;
        }
        if (pack.getItem() instanceof LappackItem) {
            chargeFromPack(pack, player.getMainHandItem());
            chargeFromPack(pack, player.getOffhandItem());
            // The heavy pack also keeps a worn Nano Suit charged.
            for (ItemStack piece : player.getArmorSlots()) {
                if (piece.getItem() instanceof NanoArmorItem) {
                    chargeFromPack(pack, piece);
                }
            }
        }
    }

    /** Last jetpack boost per player, in game time, to rate-limit clicks. */
    private static final Map<Player, Long> JETPACK_BOOSTS = new WeakHashMap<>();

    /** Right-click in the air fires the Electric Jetpack once per cooldown. */
    @SubscribeEvent
    public static void onRightClickAir(PlayerInteractEvent.RightClickItem event) {
        Player player = event.getEntity();
        if (player.level().isClientSide || player.getAbilities().mayfly) {
            return;
        }
        ItemStack pack = player.getItemBySlot(EquipmentSlot.CHEST);
        if (!(pack.getItem() instanceof JetpackItem)) {
            return;
        }
        long now = player.level().getGameTime();
        Long last = JETPACK_BOOSTS.get(player);
        if (last != null && now - last < JetpackItem.BOOST_COOLDOWN) {
            return;
        }
        if (VUItemCharge.extract(pack, JetpackItem.BOOST_COST, true) < JetpackItem.BOOST_COST) {
            // Dry pack: no thrust - the wearer keeps falling.
            return;
        }
        VUItemCharge.extract(pack, JetpackItem.BOOST_COST, false);
        Vec3 motion = player.getDeltaMovement();
        player.setDeltaMovement(motion.x, Math.max(motion.y, 0.0D) + 0.85D, motion.z);
        // Server-side velocity changes only reach the client when flagged.
        player.hurtMarked = true;
        JETPACK_BOOSTS.put(player, now);
    }

    /** Nano Suit soaks damage out of the buffer at a fixed VU rate. */
    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide) {
            return;
        }
        float damage = event.getAmount();
        if (damage <= 0.0F) {
            return;
        }
        int charge = 0;
        for (ItemStack piece : player.getArmorSlots()) {
            if (piece.getItem() instanceof NanoArmorItem nano) {
                charge += nano.getCharge(piece);
            }
        }
        if (charge <= 0) {
            return;
        }
        float absorbable = charge / (float) NanoArmorItem.VU_PER_DAMAGE;
        float absorbed = Math.min(damage, absorbable);
        if (absorbed <= 0.0F) {
            return;
        }
        int cost = Math.round(absorbed * NanoArmorItem.VU_PER_DAMAGE);
        int remaining = cost;
        for (ItemStack piece : player.getArmorSlots()) {
            if (remaining <= 0) {
                break;
            }
            if (piece.getItem() instanceof NanoArmorItem) {
                remaining -= VUItemCharge.extract(piece, remaining, false);
            }
        }
        event.setAmount(damage - absorbed);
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
