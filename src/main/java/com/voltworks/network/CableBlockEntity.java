package com.voltworks.network;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class CableBlockEntity extends BlockEntity {
    private int energizedTicks;

    public CableBlockEntity(BlockPos pos, BlockState state) {
        super(com.voltworks.registration.Registration.CABLE_BLOCK_ENTITY.get(), pos, state);
    }

    public void onLoad() {
        super.onLoad();
        VoltNetworkManager.register(this);
    }

    public void tick() {
        if (energizedTicks > 0) {
            energizedTicks--;
        }
    }

    public void markEnergized() {
        energizedTicks = 3;
    }

    public boolean isEnergized() {
        return energizedTicks > 0;
    }

    @Override
    public void setRemoved() {
        VoltNetworkManager.unregister(this);
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        VoltNetworkManager.unregister(this);
        super.onChunkUnloaded();
    }
}
