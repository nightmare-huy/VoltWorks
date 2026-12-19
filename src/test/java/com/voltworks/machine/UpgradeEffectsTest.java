package com.voltworks.machine;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class UpgradeEffectsTest {
    @Test
    void energyUpgradesAddFlatCapacity() {
        assertEquals(0, UpgradeEffects.capacityBonus(0));
        assertEquals(10_000, UpgradeEffects.capacityBonus(1));
        assertEquals(20_000, UpgradeEffects.capacityBonus(2));
        assertEquals(0, UpgradeEffects.capacityBonus(-3));
    }

    @Test
    void overclockersStackSpeedAndEnergyMultiplicatively() {
        assertEquals(1.25, UpgradeEffects.speedMultiplier(1), 1e-9);
        assertEquals(1.5625, UpgradeEffects.speedMultiplier(2), 1e-9);
        assertEquals(1.40, UpgradeEffects.energyMultiplier(1), 1e-9);
        assertEquals(1.96, UpgradeEffects.energyMultiplier(2), 1e-9);
        assertEquals(1.0, UpgradeEffects.speedMultiplier(0), 1e-9);
    }

    @Test
    void effectiveTimeShrinksAndEnergyGrowsWithOverclockers() {
        assertEquals(100, UpgradeEffects.effectiveTime(100, 0));
        assertEquals(80, UpgradeEffects.effectiveTime(100, 1));
        assertEquals(64, UpgradeEffects.effectiveTime(100, 2));
        assertTrue(UpgradeEffects.effectiveTime(1, 2) >= 1);

        assertEquals(3, UpgradeEffects.effectiveEnergy(3, 0));
        assertEquals(4, UpgradeEffects.effectiveEnergy(3, 1));
        assertEquals(6, UpgradeEffects.effectiveEnergy(3, 2));
        assertTrue(UpgradeEffects.effectiveEnergy(1, 2) >= 1);
    }
}
