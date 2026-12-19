package com.voltworks.machine;

/**
 * Pure batch-smelting arithmetic for the Electric Furnace. A batch cycle
 * smelts up to {@code batchSize} items; when the buffer cannot fund the whole
 * batch the machine smelts exactly what the paid VU covers.
 */
public final class BatchSmelting {
    /** Cycle sizes offered by the GUI toggle (index 0 = Single mode). */
    public static final int[] BATCH_SIZES = {1, 8, 16, 64};

    private BatchSmelting() {
    }

    /** Items demanded at the start of a cycle. */
    public static int demand(int batchSize, int inputCount, int outputSpace) {
        return Math.max(0, Math.min(batchSize, Math.min(inputCount, outputSpace)));
    }

    /** Items funded by {@code paid} VU at {@code energyPerItem} VU each. */
    public static int funded(int paid, int energyPerItem) {
        if (energyPerItem <= 0 || paid <= 0) {
            return 0;
        }
        return paid / energyPerItem;
    }

    /** VU left over after funding; it stays in the machine buffer. */
    public static int refund(int paid, int funded, int energyPerItem) {
        return Math.max(0, paid - Math.max(0, funded) * energyPerItem);
    }

    /** Cycles the GUI toggle forward: Single -> 8 -> 16 -> 64 -> Single. */
    public static int nextMode(int currentMode) {
        if (currentMode < 0 || currentMode >= BATCH_SIZES.length) {
            return 0;
        }
        return (currentMode + 1) % BATCH_SIZES.length;
    }

    /** Batch size for a mode index; index 0 means single smelting. */
    public static int sizeOf(int modeIndex) {
        if (modeIndex <= 0 || modeIndex >= BATCH_SIZES.length) {
            return 1;
        }
        return BATCH_SIZES[modeIndex];
    }

    /** Whether the mode index selects a batch larger than one item. */
    public static boolean isBatch(int modeIndex) {
        return modeIndex > 0 && modeIndex < BATCH_SIZES.length;
    }
}
