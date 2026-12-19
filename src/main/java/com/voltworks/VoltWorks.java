package com.voltworks;

import com.voltworks.data.VoltworksDataGen;
import com.voltworks.energy.VUCapability;
import com.voltworks.network.VoltNetworkManager;
import com.voltworks.registration.Registration;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(VoltWorks.MOD_ID)
public final class VoltWorks {
    public static final String MOD_ID = "voltworks";

    public VoltWorks() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        Registration.register(modBus);
        modBus.addListener(VUCapability::registerCapabilities);
        modBus.addListener(VoltworksDataGen::gatherData);
        modBus.addListener(Registration::buildCreativeModeTabContents);
        MinecraftForge.EVENT_BUS.addListener(VoltNetworkManager::onLevelTick);
        MinecraftForge.EVENT_BUS.addListener(VoltNetworkManager::onLevelUnload);
    }
}
