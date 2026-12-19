package com.voltworks;

import com.voltworks.data.VoltworksDataGen;
import com.voltworks.energy.VUCapability;
import com.voltworks.item.ElectricToolEvents;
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
        MinecraftForge.EVENT_BUS.addListener(VoltNetworkManager::onLevelTick);
        MinecraftForge.EVENT_BUS.addListener(VoltNetworkManager::onLevelUnload);
        MinecraftForge.EVENT_BUS.addListener(ElectricToolEvents::onBlockBreak);
        MinecraftForge.EVENT_BUS.addListener(ElectricToolEvents::onPlayerTick);
        MinecraftForge.EVENT_BUS.addListener(ElectricToolEvents::onRightClickAir);
        MinecraftForge.EVENT_BUS.addListener(ElectricToolEvents::onLivingHurt);
    }
}
