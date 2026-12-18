package com.voltworks;

import com.voltworks.energy.VUCapability;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(VoltWorks.MOD_ID)
public final class VoltWorks {
    public static final String MOD_ID = "voltworks";

    public VoltWorks() {
        FMLJavaModLoadingContext.get().getModEventBus()
                .addListener(VUCapability::registerCapabilities);
    }
}
