package com.voltworks.client;

import com.voltworks.VoltWorks;
import com.voltworks.machine.BatchSmelting;
import com.voltworks.machine.FormMode;
import com.voltworks.machine.MachineType;
import com.voltworks.menu.MachineMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.fluids.FluidStack;

import java.util.List;

public final class MachineScreen extends AbstractContainerScreen<MachineMenu> {
    /** Batch-mode button on the Electric Furnace (Single / x8 / x16 / x64). */
    private static final int TANK_X = 76;
    private static final int TANK_Y = 26;
    private static final int TANK_WIDTH = 16;
    private static final int TANK_HEIGHT = 24;
    private static final int BUTTON_X = 124;
    private static final int BUTTON_Y = 4;
    private static final int BUTTON_WIDTH = 48;
    private static final int BUTTON_HEIGHT = 12;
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
                menu.getMachineType().isMfe() ? "textures/gui/mfe_gui.png"
                        : menu.getMachineType().isBoiler() ? "textures/gui/boiler_gui.png"
                        : menu.getMachineType() == MachineType.STEEL_TANK ? "textures/gui/tank_gui.png"
                        : menu.getMachineType().isMV() ? "textures/gui/mv_machine_gui.png"
                        : menu.getMachineType().isBatBox() ? "textures/gui/batbox_gui.png"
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
        int energyColor = menu.getMachineType().isMV() ? 0xFFD98A33
                : menu.getMachineType().isBatBox() ? 0xFF62B982 : 0xFF6E9EAA;
        graphics.fill(x + 11, y + 53, x + 11 + energyWidth, y + 58, energyColor);
        for (int tick = 15; tick < 154; tick += 15) {
            graphics.fill(x + 11 + tick, y + 57, x + 12 + tick, y + 58, 0xFF33464F);
        }
        if (menu.getMaxProgress() > 0) {
            int progressWidth = Math.max(0, Math.min(22, menu.getProgress() * 22 / menu.getMaxProgress()));
            graphics.blit(texture, x + 52, y + 35, 176, 0, progressWidth, 16, 256, 256);
        }
        MachineType type = menu.getMachineType();
        boolean formButton = type.hasFormMode();
        if (type.hasBatch() || formButton) {
            boolean mv = type.isMV();
            boolean hovered = formButton ? isFormButtonAt(mouseX, mouseY) : isBatchButtonAt(mouseX, mouseY);
            int fillHover = mv ? 0xFF7A5424 : 0xFF3E5A66;
            int fillIdle = mv ? 0xFF5E4218 : 0xFF2E4A5C;
            int outline = mv ? 0xFFD98A33 : 0xFF78909A;
            int textColor = mv ? 0xF0D8A8 : 0xD4E5D8;
            graphics.fill(x + BUTTON_X, y + BUTTON_Y, x + BUTTON_X + BUTTON_WIDTH,
                    y + BUTTON_Y + BUTTON_HEIGHT, hovered ? fillHover : fillIdle);
            graphics.renderOutline(x + BUTTON_X, y + BUTTON_Y, BUTTON_WIDTH, BUTTON_HEIGHT, outline);
            String label = formButton ? formLabel() : batchLabel();
            graphics.drawString(font, label, x + BUTTON_X + (BUTTON_WIDTH - font.width(label)) / 2,
                    y + BUTTON_Y + 3, textColor, false);
        }
        for (int tank = 0; tank < menu.getTankCount(); tank++) {
            drawTank(graphics, x + TANK_X + tank * 24, y + TANK_Y, TANK_WIDTH, TANK_HEIGHT, tank);
        }
    }

    /** Vertical fluid gauge: dark frame, tinted fill from the bottom. */
    private void drawTank(GuiGraphics graphics, int x, int y, int width, int height, int tank) {
        int fluidId = menu.getTankFluidId(tank);
        int amount = menu.getTankAmount(tank);
        int capacity = Math.max(1, menu.getTankCapacity(tank));
        graphics.fill(x - 1, y - 1, x + width + 1, y + height + 1, 0xFF1C2124);
        graphics.fill(x, y, x + width, y + height, 0xFF33383C);
        if (amount > 0) {
            Fluid fluid = BuiltInRegistries.FLUID.byId(fluidId);
            int tint = fluid == null || fluid == Fluids.EMPTY
                    ? 0xFF888888
                    : IClientFluidTypeExtensions.of(fluid).getTintColor();
            int fillHeight = Math.max(1, (int) ((long) height * amount / capacity));
            int top = y + height - fillHeight;
            graphics.fill(x, top, x + width, y + height, tint | 0xFF000000);
            int surface = (tint & 0x00FFFFFF) | 0xAA000000;
            graphics.fill(x, top, x + width, Math.min(y + height, top + 1), surface);
        }
        graphics.renderOutline(x - 1, y - 1, width + 2, height + 2, 0xFF78909A);
    }

    private String batchLabel() {
        int mode = menu.getBatchMode();
        Component label = mode <= 0
                ? Component.translatable("gui.voltworks.batch.single")
                : Component.translatable("gui.voltworks.batch.n", BatchSmelting.sizeOf(mode));
        return label.getString();
    }

    private String formLabel() {
        return Component.translatable("gui.voltworks.form." + FormMode.byOrdinal(menu.getFormMode()).key)
                .getString();
    }

    private boolean isBatchButtonAt(double mouseX, double mouseY) {
        if (!menu.getMachineType().hasBatch()) {
            return false;
        }
        int x = (width - imageWidth) / 2;
        int y = (height - imageHeight) / 2;
        return mouseX >= x + BUTTON_X && mouseX < x + BUTTON_X + BUTTON_WIDTH
                && mouseY >= y + BUTTON_Y && mouseY < y + BUTTON_Y + BUTTON_HEIGHT;
    }

    private boolean isFormButtonAt(double mouseX, double mouseY) {
        if (!menu.getMachineType().hasFormMode()) {
            return false;
        }
        int x = (width - imageWidth) / 2;
        int y = (height - imageHeight) / 2;
        return mouseX >= x + BUTTON_X && mouseX < x + BUTTON_X + BUTTON_WIDTH
                && mouseY >= y + BUTTON_Y && mouseY < y + BUTTON_Y + BUTTON_HEIGHT;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && isBatchButtonAt(mouseX, mouseY)) {
            if (minecraft != null && minecraft.gameMode != null) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 0);
            }
            return true;
        }
        if (button == 0 && isFormButtonAt(mouseX, mouseY)) {
            if (minecraft != null && minecraft.gameMode != null) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 1);
            }
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (isBatchButtonAt(mouseX, mouseY)) {
            graphics.renderComponentTooltip(font, List.of(
                    Component.translatable("gui.voltworks.batch.tooltip"),
                    Component.translatable("gui.voltworks.batch.tooltip2")), mouseX, mouseY);
            return;
        }
        if (isFormButtonAt(mouseX, mouseY)) {
            graphics.renderComponentTooltip(font, List.of(
                    Component.translatable("gui.voltworks.form.tooltip"),
                    Component.translatable("gui.voltworks.form.tooltip2")), mouseX, mouseY);
            return;
        }
        for (int tank = 0; tank < menu.getTankCount(); tank++) {
            int x = (width - imageWidth) / 2 + TANK_X + tank * 24;
            int y = (height - imageHeight) / 2 + TANK_Y;
            if (mouseX >= x && mouseX < x + TANK_WIDTH && mouseY >= y && mouseY < y + TANK_HEIGHT) {
                int fluidId = menu.getTankFluidId(tank);
                Fluid fluid = BuiltInRegistries.FLUID.byId(fluidId);
                Component name = fluid == null || fluid == Fluids.EMPTY
                        ? Component.translatable("gui.voltworks.tank.empty")
                        : new FluidStack(fluid, 1).getDisplayName();
                graphics.renderComponentTooltip(font, List.of(name,
                        Component.translatable("gui.voltworks.tank.amount",
                                menu.getTankAmount(tank), menu.getTankCapacity(tank))),
                        mouseX, mouseY);
                return;
            }
        }
        super.renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);
        if (menu.getMaxVU() > 0) {
            String energy = menu.getStoredVU() + " / " + menu.getMaxVU() + " VU";
            graphics.drawString(font, energy, 8, 20, 0x2E4A5C, false);
        }
        int structureError = menu.getStructureError();
        if (structureError > 0) {
            graphics.drawString(font, Component.translatable("gui.voltworks.structure.e" + structureError),
                    8, 64, 0xE05A4A, false);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }
}
