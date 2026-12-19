package com.voltworks.block;

import com.voltworks.block.entity.VoltBlockEntity;
import com.voltworks.energy.VUStorage;
import com.voltworks.energy.VoltageTier;
import com.voltworks.registration.Registration;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Generates10 VU/t (inside the specified8-12 band) while the sun is up,
 * the sky is visible and it is not raining.
 */
public final class SolarPanelBlockEntity extends VoltBlockEntity {
    private static final int GENERATE_PER_TICK = 10;
    private static final int BUFFER = 2_000;

    public SolarPanelBlockEntity(BlockPos pos, BlockState state) {
        super(Registration.SOLAR_BLOCK_ENTITY.get(), pos, state,
                new VUStorage(BUFFER, VoltageTier.MV, VoltageTier.MV, false, true));
    }

    public static void tick(Level level, BlockPos pos, BlockState state, SolarPanelBlockEntity self) {
        if (self.getStoredVU() >= self.getMaxVU()) {
            return;
        }
        if (!level.isDayTime() || level.isRaining() || !level.canSeeSky(pos.above())) {
            return;
        }
        self.setStoredVU(self.getStoredVU() + GENERATE_PER_TICK);
    }
}
