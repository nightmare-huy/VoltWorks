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
        this.titleLabelX = 8;
        this.titleLabelY = 6;
        this.inventoryLabelX = 8;
        this.inventoryLabelY = 72;
        this.texture = new ResourceLocation(VoltWorks.MOD_ID,
                menu.getMachineType().isBatBox() ? "textures/gui/batbox_gui.png"
                        : menu.getMachineType().isGenerator() ? "textures/gui/generator_gui.png"
                        : "textures/gui/machine_gui.png");
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = (width - imageWidth) / 2;
        int y = (height - imageHeight) / 2;
        graphics.blit(texture, x, y, 0, 0, imageWidth, imageHeight, 256, 256);

        int energyWidth = menu.getMaxVU() <= 0 ? 0
                : Math.max(0, Math.min(154, (int) (154.0F * menu.getStoredVU() / menu.getMaxVU())));
        int energyColor = menu.getMachineType().isBatBox() ? 0xFF62B982 : 0xFF6E9EAA;
        graphics.fill(x + 11, y + 53, x + 11 + energyWidth, y + 58, energyColor);
        for (int tick = 15; tick < 154; tick += 15) {
            graphics.fill(x + 11 + tick, y + 57, x + 12 + tick, y + 58, 0xFF33464F);
        }
        if (menu.getMaxProgress() > 0) {
            int progressWidth = Math.max(0, Math.min(22, menu.getProgress() * 22 / menu.getMaxProgress()));
            graphics.blit(texture, x + 52, y + 35, 176, 0, progressWidth, 16, 256, 256);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);
        String energy = menu.getStoredVU() + " / " + menu.getMaxVU() + " VU";
        graphics.drawString(font, energy, 8, 20, 0x2E4A5C, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }
}
