package com.voltworks.network;

import com.voltworks.energy.IVUStorage;
import com.voltworks.energy.VoltageTier;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/** Pure graph and transfer algorithms shared by the world network and tests. */
public final class VoltNetwork {
    private VoltNetwork() {
    }

    /** A capability endpoint and the block/item identity that owns it. */
    public record Endpoint(IVUStorage storage, Object owner) {
        public Endpoint {
            if (storage == null || owner == null) {
                throw new NullPointerException("Endpoint storage and owner are required");
            }
        }
    }

    /**
     * Finds connected components with an iterative BFS. The visited set makes
     * cycles and back-edges harmless and avoids recursive stack growth.
     */
    public static <T> List<Set<T>> connectedComponents(Collection<T> nodes,
            Function<T, ? extends Collection<T>> neighbours) {
        Set<T> unvisited = new LinkedHashSet<>(nodes);
        List<Set<T>> result = new ArrayList<>();
        while (!unvisited.isEmpty()) {
            T start = unvisited.iterator().next();
            Set<T> component = new LinkedHashSet<>();
            ArrayDeque<T> queue = new ArrayDeque<>();
            queue.add(start);
            unvisited.remove(start);
            component.add(start);
            while (!queue.isEmpty()) {
                T current = queue.removeFirst();
                for (T next : neighbours.apply(current)) {
                    if (unvisited.remove(next)) {
                        component.add(next);
                        queue.addLast(next);
                    }
                }
            }
            result.add(component);
        }
        return result;
    }

    /** Outcome of a tier-aware transfer: energy moved plus overloaded sinks. */
    public record TransferResult(int moved, List<Object> overloaded) {
        public TransferResult {
            overloaded = List.copyOf(overloaded);
        }

        public boolean isOverloaded() {
            return !overloaded.isEmpty();
        }
    }

    /**
     * Tier-aware LV/MV transfer. A sink whose input tier is below the source
     * tier is an overload: the whole tick aborts without moving anything and
     * the caller receives the offending endpoints to destroy. LV transfers
     * behave exactly like the legacy method.
     */
    public static TransferResult transferTiered(List<Endpoint> endpoints, VoltageTier tier, int maxTransfer) {
        List<Object> overloaded = new ArrayList<>();
        for (Endpoint endpoint : endpoints) {
            IVUStorage storage = endpoint.storage();
            if (storage.canReceive() && !tier.isAtMost(storage.getMaxInputTier())) {
                overloaded.add(endpoint.owner());
            }
        }
        if (!overloaded.isEmpty()) {
            return new TransferResult(0, overloaded);
        }
        int budget = Math.min(maxTransfer, tier.getMaxPacketVU());
        if (budget <= 0) {
            return new TransferResult(0, List.of());
        }
        int moved = 0;
        for (Endpoint source : endpoints) {
            if (moved >= budget || !source.storage().canExtract()) {
                continue;
            }
            int available = source.storage().extractVU(tier,
                    Math.min(budget - moved, tier.getMaxPacketVU()), true);
            if (available <= 0) {
                continue;
            }
            // Fair shares: every eligible sink gets an equal slice of what
            // this source can offer, so HashMap iteration order can never
            // starve one machine while another hoards the whole packet.
            int eligible = 0;
            for (Endpoint sink : endpoints) {
                if (!source.owner().equals(sink.owner()) && sink.storage().canReceive()) {
                    eligible++;
                }
            }
            if (eligible == 0) {
                continue;
            }
            int share = Math.max(1, Math.min(available, budget - moved) / eligible);
            for (Endpoint sink : endpoints) {
                if (moved >= budget || available <= 0
                        || source.owner().equals(sink.owner()) || !sink.storage().canReceive()) {
                    continue;
                }
                int requested = Math.min(share, Math.min(available, budget - moved));
                int accepted = sink.storage().receiveVU(tier, requested, true);
                if (accepted <= 0) {
                    continue;
                }
                int extracted = source.storage().extractVU(tier, accepted, false);
                if (extracted <= 0) {
                    continue;
                }
                int received = sink.storage().receiveVU(tier, extracted, false);
                available -= received;
                moved += received;
                if (received < extracted) {
                    // A deterministic storage should not take this branch. Keep
                    // the source consistent if a custom capability is not atomic.
                    source.storage().receiveVU(tier, extracted - received, false);
                }
            }
            // Leftovers (rounding, mid-pass fills) go to the first sink that
            // still accepts, bounded by the packet budget.
            for (Endpoint sink : endpoints) {
                if (moved >= budget || available <= 0
                        || source.owner().equals(sink.owner()) || !sink.storage().canReceive()) {
                    continue;
                }
                int requested = Math.min(available, budget - moved);
                int accepted = sink.storage().receiveVU(tier, requested, true);
                if (accepted <= 0) {
                    continue;
                }
                int extracted = source.storage().extractVU(tier, accepted, false);
                if (extracted <= 0) {
                    continue;
                }
                int received = sink.storage().receiveVU(tier, extracted, false);
                available -= received;
                moved += received;
                if (received < extracted) {
                    source.storage().receiveVU(tier, extracted - received, false);
                }
            }
        }
        return new TransferResult(moved, List.of());
    }

    /**
     * Moves at most 32 VU in one LV network tick. Simulation is used before
     * mutation so a full sink cannot accidentally drain a source.
     */
    public static int transfer(List<Endpoint> endpoints, int maxTransfer) {
        return transferTiered(endpoints, VoltageTier.LV, maxTransfer).moved();
    }
}
