package com.panda.createnavigated.menu;

import com.panda.createnavigated.blockentity.OnboardNavControllerBlockEntity;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import org.jetbrains.annotations.NotNull;

public class NavControllerScreen extends AbstractContainerScreen<NavControllerMenu> {
    private static final int BG_DARK_BLUE = 0xFF283747;     // Soft Create-style dark slate blue
    private static final int PANEL_BORDER = 0xFF141D26;
    private static final int SLOT_BG = 0xFF1E2B38;
    private static final int SLOT_BORDER = 0xFF476078;
    private static final int GOLD_TEXT = 0xFFE6C27A;       // Warm Create brass/gold
    private static final int GOLD_ACCENT = 0xFFD4A857;
    private static final int GHOST_BG = 0xFF2E273B;
    private static final int GHOST_BORDER = 0xFFB589D6;

    public NavControllerScreen(NavControllerMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
    }

    @Override
    protected void init() {
        super.init();

        addRenderableWidget(Button.builder(Component.literal("Cards"), btn ->
                this.menu.setActiveTab(NavControllerMenu.Tab.CARDS)
        ).bounds(this.leftPos + 6, this.topPos - 18, 56, 16).build());

        addRenderableWidget(Button.builder(Component.literal("Links"), btn ->
                this.menu.setActiveTab(NavControllerMenu.Tab.LINKS)
        ).bounds(this.leftPos + 66, this.topPos - 18, 56, 16).build());
    }

    @Override
    protected void renderLabels(@NotNull GuiGraphics guiGraphics, int mouseX, int mouseY) {
        guiGraphics.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, GOLD_TEXT, false);
        guiGraphics.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, GOLD_TEXT, false);
    }

    @Override
    protected void renderBg(@NotNull GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;

        guiGraphics.fill(x, y, x + this.imageWidth, y + this.imageHeight, BG_DARK_BLUE);
        guiGraphics.renderOutline(x, y, this.imageWidth, this.imageHeight, PANEL_BORDER);
        guiGraphics.renderOutline(x + 1, y + 1, this.imageWidth - 2, this.imageHeight - 2, GOLD_ACCENT);

        for (Slot slot : this.menu.slots) {
            if (!slot.isActive()) continue;
            int sx = x + slot.x - 1;
            int sy = y + slot.y - 1;
            guiGraphics.fill(sx, sy, sx + 18, sy + 18, SLOT_BG);
            guiGraphics.renderOutline(sx, sy, 18, 18, SLOT_BORDER);
        }

        if (this.menu.getActiveTab() == NavControllerMenu.Tab.CARDS) {
            guiGraphics.renderOutline(x + 24, y + 33, 20, 20, 0xFF55D68A); // Storage Disk
            guiGraphics.renderOutline(x + 60, y + 33, 20, 20, 0xFF4AA3FF); // Route Plan
            guiGraphics.drawString(this.font, "Disk", x + 25, y + 57, GOLD_TEXT, false);
            guiGraphics.drawString(this.font, "Plan", x + 61, y + 57, GOLD_TEXT, false);
        } else {
            OnboardNavControllerBlockEntity be = this.menu.blockEntity;
            guiGraphics.drawString(this.font, "Redstone Links", x + 26, y + 22, GOLD_TEXT, false);
            if (be != null) {
                for (int i = 0; i < be.ghostLinks.size(); i++) {
                    int gx = x + 26 + i * 18;
                    int gy = y + 35;
                    guiGraphics.fill(gx - 1, gy - 1, gx + 17, gy + 17, GHOST_BG);
                    guiGraphics.renderOutline(gx - 1, gy - 1, 18, 18, GHOST_BORDER);

                    var stack = be.ghostLinks.get(i);
                    if (!stack.isEmpty()) {
                        guiGraphics.renderFakeItem(stack, gx, gy);
                    }
                }
            }
        }
    }

    @Override
    public void render(@NotNull GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(guiGraphics, mouseX, mouseY, partialTick);
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        this.renderTooltip(guiGraphics, mouseX, mouseY);
    }
}
