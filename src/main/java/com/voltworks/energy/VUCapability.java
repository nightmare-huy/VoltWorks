package com.voltworks.energy;

import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;
import net.minecraftforge.common.capabilities.RegisterCapabilitiesEvent;

/** Registration and token for Voltworks' native VU capability. */
public final class VUCapability {
    public static final Capability<IVUStorage> VU_STORAGE =
            CapabilityManager.get(new CapabilityToken<>() { });

    private VUCapability() {
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.register(IVUStorage.class);
    }
}
