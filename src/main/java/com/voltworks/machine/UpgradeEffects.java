package com.voltworks.machine;

/**
 * Pure upgrade math shared by machines and unit tests. Every machine has two
 * upgrade slots; effects of the same upgrade stack multiplicatively.
 */
public final class UpgradeEffects {
    /** Number of upgrade slots in every machine. */
    public static final int SLOTS = 2;
    /** Per-slot VU buffer bonus of the Energy Storage upgrade. */
    public static final int ENERGY_CAPACITY_BONUS = 10_000;
    /** Per-slot speed factor of the Overclocker upgrade. */
    public static final double OVERCLOCK_SPEED = 1.25;
    /** Per-slot energy-cost factor of the Overclocker upgrade. */
    public static final double OVERCLOCK_ENERGY = 1.40;

    private UpgradeEffects() {
    }

    /** Flat capacity added by {@code count} Energy Storage upgrades. */
    public static int capacityBonus(int count) {
        return Math.max(0, count) * ENERGY_CAPACITY_BONUS;
    }

    /** Processing speed multiplier; 1.25^n for n overclockers. */
    public static double speedMultiplier(int count) {
        return Math.pow(OVERCLOCK_SPEED, Math.max(0, count));
    }

    /** Energy-cost multiplier; 1.40^n for n overclockers. */
    public static double energyMultiplier(int count) {
        return Math.pow(OVERCLOCK_ENERGY, Math.max(0, count));
    }

    /** Effective cycle length in ticks for a base duration. */
    public static int effectiveTime(int baseTime, int count) {
        return Math.max(1, (int) Math.round(baseTime / speedMultiplier(count)));
    }

    /** Effective per-tick energy cost for a base cost. */
    public static int effectiveEnergy(int baseEnergy, int count) {
        return Math.max(1, (int) Math.round(baseEnergy * energyMultiplier(count)));
    }
}
