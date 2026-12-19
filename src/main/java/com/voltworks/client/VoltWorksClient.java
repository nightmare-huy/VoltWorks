package com.voltworks.client;

import com.voltworks.VoltWorks;
import com.voltworks.item.GuideBookItem;
import com.voltworks.menu.MachineMenu;
import com.voltworks.registration.Registration;
import net.minecraft.client.Minecraft;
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
            net.minecraft.client.renderer.blockentity.BlockEntityRenderers.register(
                    Registration.MULTIBLOCK_CONTROLLER_BLOCK_ENTITY.get(),
                    MultiblockHologramRenderer::new);
            // The manual is a common item; the screen lives only on this side.
            GuideBookItem.setScreenOpener(() ->
                    Minecraft.getInstance().setScreen(new GuidebookScreen()));
            // The gelwood sapling uses a cross model with a transparent
            // background; without the cutout layer its alpha would render black.
            // Forge 1.20.1 exposes this as setRenderLayer (see the Forge patch
            // for ItemBlockRenderTypes), not the vanilla-named helper.
            ItemBlockRenderTypes.setRenderLayer(Registration.GELWOOD_SAPLING.get(), RenderType.cutout());
        });
    }
}
