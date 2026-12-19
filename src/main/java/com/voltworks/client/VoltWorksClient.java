package com.voltworks.client;

import com.voltworks.VoltWorks;
import com.voltworks.menu.MachineMenu;
import com.voltworks.registration.Registration;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

@Mod.EventBusSubscriber(modid = VoltWorks.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class VoltWorksClient {
    private VoltWorksClient() {
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            MenuScreens.register(Registration.MACHINE_MENU.get(), MachineScreen::new);
            // The gelwood sapling uses a cross model with a transparent
            // background; without the cutout layer its alpha would render black.
            ItemBlockRenderTypes.setRenderType(Registration.GELWOOD_SAPLING.get(), RenderType.cutout());
        });
    }
}
