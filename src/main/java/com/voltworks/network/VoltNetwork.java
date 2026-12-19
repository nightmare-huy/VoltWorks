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

    /**
     * Moves at most 32 VU in one LV network tick. Simulation is used before
     * mutation so a full sink cannot accidentally drain a source.
     */
    public static int transfer(List<Endpoint> endpoints, int maxTransfer) {
        int budget = Math.min(maxTransfer, VoltageTier.LV.getMaxPacketVU());
        if (budget <= 0) {
            return 0;
        }
        int moved = 0;
        for (Endpoint source : endpoints) {
            if (moved >= budget || !source.storage().canExtract()) {
                continue;
            }
            int available = source.storage().extractVU(VoltageTier.LV,
                    Math.min(budget - moved, VoltageTier.LV.getMaxPacketVU()), true);
            if (available <= 0) {
                continue;
            }
            for (Endpoint sink : endpoints) {
                if (moved >= budget || source.owner().equals(sink.owner()) || !sink.storage().canReceive()) {
                    continue;
                }
                int requested = Math.min(available, budget - moved);
                int accepted = sink.storage().receiveVU(VoltageTier.LV, requested, true);
                if (accepted <= 0) {
                    continue;
                }
                int extracted = source.storage().extractVU(VoltageTier.LV, accepted, false);
                if (extracted <= 0) {
                    continue;
                }
                int received = sink.storage().receiveVU(VoltageTier.LV, extracted, false);
                available -= received;
                moved += received;
                if (received < extracted) {
                    // A deterministic storage should not take this branch. Keep
                    // the source consistent if a custom capability is not atomic.
                    source.storage().receiveVU(VoltageTier.LV, extracted - received, false);
                }
                if (available <= 0) {
                    break;
                }
            }
        }
        return moved;
    }
}
