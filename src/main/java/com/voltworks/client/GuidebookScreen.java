package com.voltworks.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/**
 * VoltWorks Manual screen: table of contents on the left, chapter text on
 * the right, paging with arrow buttons. All copy lives in the lang files
 * (en_us / ru_ru) under the {@code guide.voltworks.*} keys.
 */
public final class GuidebookScreen extends Screen {
    /** Paragraph counts per chapter; must match the guide.voltworks.cN.pM keys. */
    private static final int[] PARAGRAPHS = {4, 3, 3, 3, 4, 4, 4, 4, 4};
    private static final int PANEL_WIDTH = 308;
    private static final int PANEL_HEIGHT = 204;
    private static final int TOC_WIDTH = 104;
    private static final int PADDING = 8;

    private int chapter;

    public GuidebookScreen() {
        super(Component.translatable("guide.voltworks.title"));
    }

    private int panelX() {
        return (width - PANEL_WIDTH) / 2;
    }

    private int panelY() {
        return (height - PANEL_HEIGHT) / 2;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        int x = panelX();
        int y = panelY();
        graphics.fill(x - 2, y - 2, x + PANEL_WIDTH + 2, y + PANEL_HEIGHT + 2, 0xFF0B1217);
        graphics.fill(x, y, x + PANEL_WIDTH, y + PANEL_HEIGHT, 0xFF17242C);
        graphics.fill(x, y, x + TOC_WIDTH, y + PANEL_HEIGHT, 0xFF101920);
        renderToc(graphics, x, y, mouseX, mouseY);
        renderChapter(graphics, x, y, mouseX, mouseY);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void renderToc(GuiGraphics graphics, int x, int y, int mouseX, int mouseY) {
        graphics.drawString(font, Component.translatable("guide.voltworks.toc"),
                x + PADDING, y + PADDING, 0x9AACAF, false);
        for (int index = 0; index < PARAGRAPHS.length; index++) {
            int entryY = y + PADDING + 14 + index * 16;
            boolean hovered = mouseX >= x + PADDING && mouseX < x + TOC_WIDTH - PADDING
                    && mouseY >= entryY - 2 && mouseY < entryY + 12;
            if (hovered || index == chapter) {
                graphics.fill(x + PADDING - 2, entryY - 2, x + TOC_WIDTH - PADDING + 2,
                        entryY + 12, index == chapter ? 0xFF2E4A5C : 0xFF20313A);
            }
            Component title = Component.translatable("guide.voltworks.c" + (index + 1) + ".t");
            List<FormattedCharSequence> lines = font.split(title, TOC_WIDTH - PADDING * 2);
            graphics.drawString(font, lines.get(0), x + PADDING, entryY,
                    index == chapter ? 0xD4E5D8 : 0x8FA3AB, false);
        }
    }

    private void renderChapter(GuiGraphics graphics, int x, int y, int mouseX, int mouseY) {
        int contentX = x + TOC_WIDTH + PADDING;
        int contentWidth = PANEL_WIDTH - TOC_WIDTH - PADDING * 2;
        Component title = Component.translatable("guide.voltworks.c" + (chapter + 1) + ".t");
        graphics.drawString(font, title, contentX, y + PADDING, 0xE0A32E, false);
        int cursor = y + PADDING + 14;
        for (int paragraph = 1; paragraph <= PARAGRAPHS[chapter]; paragraph++) {
            Component text = Component.translatable(
                    "guide.voltworks.c" + (chapter + 1) + ".p" + paragraph);
            for (FormattedCharSequence line : font.split(text, contentWidth)) {
                graphics.drawString(font, line, contentX, cursor, 0xD4E5D8, false);
                cursor += 9;
            }
            cursor += 3;
        }
        // Paging controls.
        int arrowY = y + PANEL_HEIGHT - 18;
        boolean prevHover = inRect(mouseX, mouseY, contentX, arrowY, 20, 14);
        boolean nextHover = inRect(mouseX, mouseY, contentX + contentWidth - 20, arrowY, 20, 14);
        graphics.fill(contentX, arrowY, contentX + 20, arrowY + 14, prevHover ? 0xFF3E5A66 : 0xFF2E4A5C);
        graphics.fill(contentX + contentWidth - 20, arrowY, contentX + contentWidth, arrowY + 14,
                nextHover ? 0xFF3E5A66 : 0xFF2E4A5C);
        graphics.drawString(font, "<", contentX + 7, arrowY + 3, 0xD4E5D8, false);
        graphics.drawString(font, ">", contentX + contentWidth - 13, arrowY + 3, 0xD4E5D8, false);
        String page = (chapter + 1) + " / " + PARAGRAPHS.length;
        graphics.drawString(font, page, contentX + (contentWidth - font.width(page)) / 2,
                arrowY + 3, 0x8FA3AB, false);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        int x = panelX();
        int y = panelY();
        for (int index = 0; index < PARAGRAPHS.length; index++) {
            int entryY = y + PADDING + 14 + index * 16;
            if (inRect(mouseX, mouseY, x + PADDING, entryY - 2, TOC_WIDTH - PADDING * 2, 14)) {
                chapter = index;
                return true;
            }
        }
        int contentX = x + TOC_WIDTH + PADDING;
        int contentWidth = PANEL_WIDTH - TOC_WIDTH - PADDING * 2;
        int arrowY = y + PANEL_HEIGHT - 18;
        if (inRect(mouseX, mouseY, contentX, arrowY, 20, 14)) {
            chapter = (chapter + PARAGRAPHS.length - 1) % PARAGRAPHS.length;
            return true;
        }
        if (inRect(mouseX, mouseY, contentX + contentWidth - 20, arrowY, 20, 14)) {
            chapter = (chapter + 1) % PARAGRAPHS.length;
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private static boolean inRect(double mouseX, double mouseY, int rx, int ry, int rw, int rh) {
        return mouseX >= rx && mouseX < rx + rw && mouseY >= ry && mouseY < ry + rh;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
