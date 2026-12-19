package com.voltworks.block;

import com.voltworks.energy.VUStorage;
import com.voltworks.energy.VoltageTier;

/**
 * Pure transformer flow rules over a shared VU pool. The block entity reads
 * its mode/facing from the block state and delegates here, so the whole
 * side/tier matrix is unit-testable without Minecraft classes.
 *
 * <p>Geometry: the primary (FACING) face is MV-rated, the other five faces
 * are LV-rated. Mode picks the direction of flow:
 * step-down receives MV on primary and extracts LV on the rest,
 * step-up extracts MV on primary and receives LV on the rest.
 */
public final class TransformerLogic {
    private final VUStorage pool;

    public TransformerLogic(VUStorage pool) {
        if (pool == null) {
            throw new NullPointerException("pool");
        }
        this.pool = pool;
    }

    public static boolean canReceive(TransformerMode mode, boolean primary) {
        return mode.receivesOnPrimary() == primary;
    }

    public static boolean canExtract(TransformerMode mode, boolean primary) {
        return !canReceive(mode, primary);
    }

    /** Highest tier this face accepts (primary is MV-rated, others LV). */
    public static VoltageTier inputCap(boolean primary) {
        return primary ? VoltageTier.MV : VoltageTier.LV;
    }

    /** Highest tier this face may emit (primary is MV-rated, others LV). */
    public static VoltageTier outputCap(boolean primary) {
        return primary ? VoltageTier.MV : VoltageTier.LV;
    }

    public int receive(TransformerMode mode, boolean primary, VoltageTier sourceTier, int maxReceive,
                       boolean simulate) {
        if (!canReceive(mode, primary) || sourceTier == null || !sourceTier.isAtMost(inputCap(primary))) {
            return 0;
        }
        // The face itself is rate-limited to its own packet size: an LV
        // face moves at most32 VU per operation regardless of the request.
        int bounded = Math.min(maxReceive, inputCap(primary).getMaxPacketVU());
        return pool.receiveVU(sourceTier, bounded, simulate);
    }

    public int extract(TransformerMode mode, boolean primary, VoltageTier requestedTier, int maxExtract,
                       boolean simulate) {
        if (!canExtract(mode, primary) || requestedTier == null || !requestedTier.isAtMost(outputCap(primary))) {
            return 0;
        }
        int bounded = Math.min(maxExtract, outputCap(primary).getMaxPacketVU());
        return pool.extractVU(requestedTier, bounded, simulate);
    }

    public int getStoredVU() {
        return pool.getStoredVU();
    }

    public int getMaxVU() {
        return pool.getMaxVU();
    }
}
