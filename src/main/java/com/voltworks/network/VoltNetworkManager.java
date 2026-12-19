package com.voltworks.network;

import com.voltworks.block.CableBlock;
import com.voltworks.energy.IVUStorage;
import com.voltworks.energy.SideStorageView;
import com.voltworks.energy.VUCapability;
import com.voltworks.energy.VoltageTier;
import com.voltworks.machine.MachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.common.util.LazyOptional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/** Server-side, dirty-driven cable network registry. */
public final class VoltNetworkManager {
    private static final Map<Level, NetworkState> STATES = new WeakHashMap<>();

    private VoltNetworkManager() {
    }

    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.level.isClientSide) {
            return;
        }
        state(event.level).tick();
    }

    /**
     * NetworkState keeps a strong reference to its Level, which would pin the
     * entry inside the WeakHashMap forever if the world is unloaded (single
     * player world switch). Drop the whole state as soon as the level unloads.
     */
    public static void onLevelUnload(net.minecraftforge.event.level.LevelEvent.Unload event) {
        if (event.getLevel() instanceof Level level) {
            STATES.remove(level);
        }
    }

    public static void register(CableBlockEntity cable) {
        Level level = cable.getLevel();
        if (level != null && !level.isClientSide) {
            NetworkState state = state(level);
            state.cables.put(cable.getBlockPos(), cable);
            state.dirty = true;
        }
    }

    public static void unregister(CableBlockEntity cable) {
        Level level = cable.getLevel();
        if (level != null && !level.isClientSide) {
            NetworkState state = state(level);
            state.cables.remove(cable.getBlockPos());
            state.dirty = true;
        }
    }

    public static void markDirty(Level level, BlockPos pos) {
        if (!level.isClientSide) {
            state(level).dirty = true;
        }
    }

    private static NetworkState state(Level level) {
        return STATES.computeIfAbsent(level, NetworkState::new);
    }

    /** One-line topology dump for GameTest failure messages. */
    public static String debugSummary(Level level) {
        NetworkState state = STATES.get(level);
        if (state == null) {
            return "net[unregistered]";
        }
        StringBuilder summary = new StringBuilder("net[cables=").append(state.cables.size())
                .append(" dirty=").append(state.dirty);
        for (java.util.Set<BlockPos> component : state.networks) {
            summary.append(" comp=").append(component.size());
        }
        summary.append(']');
        for (java.util.Map.Entry<BlockPos, CableBlockEntity> entry : state.cables.entrySet()) {
            summary.append(' ').append(entry.getKey())
                    .append(entry.getValue().isRemoved() ? "X" : "ok");
        }
        return summary.toString();
    }

    private static final class NetworkState {
        private final Level level;
        private final Map<BlockPos, CableBlockEntity> cables = new HashMap<>();
        private java.util.List<Set<BlockPos>> networks = new ArrayList<>();
        private boolean dirty = true;

        private NetworkState(Level level) {
            this.level = level;
        }

        private void tick() {
            boolean dropped = cables.entrySet().removeIf(entry -> entry.getValue().isRemoved()
                    || level.getBlockEntity(entry.getKey()) != entry.getValue());
            if (dropped) {
                // Safety net: unregister normally marks dirty, but a replaced or
                // silently discarded entity must invalidate the topology too.
                dirty = true;
            }
            for (CableBlockEntity cable : cables.values()) {
                cable.tick();
            }
            if (dirty) {
                rebuild();
            }
            for (Set<BlockPos> network : networks) {
                transfer(network);
            }
        }

        private void rebuild() {
            networks = VoltNetwork.connectedComponents(cables.keySet(), pos -> {
                java.util.List<BlockPos> adjacent = new ArrayList<>(6);
                for (Direction direction : Direction.values()) {
                    BlockPos next = pos.relative(direction);
                    if (cables.containsKey(next) && CableBlock.conductsTowards(level, pos, direction)) {
                        adjacent.add(next);
                    }
                }
                return adjacent;
            });
            dirty = false;
        }

        private void transfer(Set<BlockPos> network) {
            Map<EndpointKey, VoltNetwork.Endpoint> endpoints = new LinkedHashMap<>();
            for (BlockPos cablePos : network) {
                for (Direction direction : Direction.values()) {
                    BlockPos endpointPos = cablePos.relative(direction);
                    if (cables.containsKey(endpointPos)) {
                        continue;
                    }
                    // Severed arms (wire cutters) expose no endpoint.
                    if (!CableBlock.conductsTowards(level, cablePos, direction)) {
                        continue;
                    }
                    BlockEntity blockEntity = level.getBlockEntity(endpointPos);
                    if (blockEntity == null) {
                        continue;
                    }
                    Direction side = direction.getOpposite();
                    LazyOptional<IVUStorage> capability = blockEntity.getCapability(VUCapability.VU_STORAGE, side);
                    if (capability.isPresent()) {
                        IVUStorage storage = capability.orElseThrow(() -> new IllegalStateException("Empty VU capability"));
                        IVUStorage view = storage instanceof SideStorageView ? storage : new SideStorageView(storage, side);
                        endpoints.putIfAbsent(new EndpointKey(endpointPos, side),
                                new VoltNetwork.Endpoint(view, endpointPos));
                    }
                }
            }
            // The network runs at the highest output tier of its sources.
            // LV cables cannot survive MV, and LV machines fed MV explode.
            VoltageTier networkTier = VoltageTier.LV;
            for (VoltNetwork.Endpoint endpoint : endpoints.values()) {
                IVUStorage storage = endpoint.storage();
                if (storage.canExtract() && storage.getMaxOutputTier().ordinal() > networkTier.ordinal()) {
                    networkTier = storage.getMaxOutputTier();
                }
            }
            VoltNetwork.TransferResult result = VoltNetwork.transferTiered(
                    new ArrayList<>(endpoints.values()), networkTier, networkTier.getMaxPacketVU());
            if (networkTier.ordinal() > VoltageTier.LV.ordinal()) {
                // Under-rated wires short out; wires rated for this tier
                // (gold at MV) survive and keep carrying the network.
                burnCables(network, networkTier);
            }
            if (result.isOverloaded()) {
                explodeOverloadedMachines(result.overloaded());
                return;
            }
            if (result.moved() > 0) {
                for (BlockPos cablePos : network) {
                    CableBlockEntity cable = cables.get(cablePos);
                    if (cable != null) {
                        cable.markEnergized();
                    }
                }
            }
        }

        /** Wires rated below the network tier short out and burn. */
        private void burnCables(Set<BlockPos> network, VoltageTier networkTier) {
            for (BlockPos cablePos : network) {
                if (!(level.getBlockState(cablePos).getBlock() instanceof CableBlock cable)) {
                    continue;
                }
                if (cable.getRating().ordinal() >= networkTier.ordinal()) {
                    continue;
                }
                level.destroyBlock(cablePos, false);
                if (level instanceof ServerLevel serverLevel) {
                    serverLevel.sendParticles(ParticleTypes.SMOKE, cablePos.getX() + 0.5, cablePos.getY() + 0.5,
                            cablePos.getZ() + 0.5, 6, 0.1, 0.1, 0.1, 0.02);
                }
                level.playSound(null, cablePos, SoundEvents.REDSTONE_TORCH_BURNOUT, SoundSource.BLOCKS, 0.8F, 1.4F);
            }
        }

        /** Machines fed above their tier explode, dropping their casing. */
        private void explodeOverloadedMachines(java.util.List<Object> owners) {
            for (Object owner : owners) {
                if (!(owner instanceof BlockPos pos) || !(level.getBlockEntity(pos) instanceof MachineBlockEntity)) {
                    continue;
                }
                level.explode(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                        1.5F, Level.ExplosionInteraction.BLOCK);
            }
        }

        private record EndpointKey(BlockPos pos, Direction side) {
        }
    }
}
