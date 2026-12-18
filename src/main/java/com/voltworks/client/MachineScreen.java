package com.voltworks.client;

import com.voltworks.VoltWorks;
import com.voltworks.menu.MachineMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

public final class MachineScreen extends AbstractContainerScreen<MachineMenu> {
    private final ResourceLocation texture;

    public MachineScreen(MachineMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
        this.inventoryLabelY = 72;
        this.texture = new ResourceLocation(VoltWorks.MOD_ID,
                menu.getMachineType().isBatBox() ? "textures/gui/batbox_gui.png" : "textures/gui/machine_gui.png");
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = (width - imageWidth) / 2;
        int y = (height - imageHeight) / 2;
        graphics.blit(texture, x, y, 0, 0, imageWidth, imageHeight, 256, 256);

        int energyWidth = menu.getMaxVU() <= 0 ? 0 : (int) (154.0F * menu.getStoredVU() / menu.getMaxVU());
        graphics.fill(x + 11, y + 53, x + 11 + energyWidth, y + 58, 0xFF55C77A);
        if (menu.getMaxProgress() > 0) {
            int progressWidth = menu.getProgress() * 24 / menu.getMaxProgress();
            graphics.blit(texture, x + 52, y + 35, 176, 0, progressWidth, 8, 256, 256);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, 8, 6, 0xE8E8E8, false);
        graphics.drawString(font, inventory.getDisplayName(), inventoryLabelX, inventoryLabelY, 0xE8E8E8, false);
        String energy = menu.getStoredVU() + " / " + menu.getMaxVU() + " VU";
        graphics.drawString(font, energy, 8, 20, 0xA8D8FF, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }
}
