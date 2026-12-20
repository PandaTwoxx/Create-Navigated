package com.panda.createnavigated.menu;

import com.panda.createnavigated.blockentity.OnboardNavControllerBlockEntity;
import com.panda.createnavigated.network.SetGhostLinkPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

public class NavControllerScreen extends AbstractContainerScreen<NavControllerMenu> {
    private static final int BG_DARK_BLUE = 0xFF283747;
    private static final int PANEL_BORDER = 0xFF141D26;
    private static final int SLOT_BG = 0xFF1E2B38;
    private static final int SLOT_BORDER = 0xFF476078;
    private static final int GOLD_TEXT = 0xFFE6C27A;
    private static final int GOLD_ACCENT = 0xFFD4A857;
    private static final int GHOST_BG = 0xFF2E273B;
    private static final int GHOST_BORDER = 0xFFB589D6;

    public record GhostSlotTarget(int ghostIndex, int x, int y, int width, int height) {}

    public NavControllerScreen(NavControllerMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 236;
        this.inventoryLabelY = NavControllerMenu.PLAYER_INV_Y - 11;
    }

    @Override
    protected void init() {
        super.init();

        addRenderableWidget(Button.builder(Component.literal("Cards"), btn ->
                switchTab(NavControllerMenu.Tab.CARDS)
        ).bounds(this.leftPos + 6, this.topPos - 18, 56, 16).build());

        addRenderableWidget(Button.builder(Component.literal("Links"), btn ->
                switchTab(NavControllerMenu.Tab.LINKS)
        ).bounds(this.leftPos + 66, this.topPos - 18, 56, 16).build());

    }

    private void switchTab(NavControllerMenu.Tab tab) {
        this.menu.setActiveTab(tab);
        if (this.minecraft != null && this.minecraft.gameMode != null) {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, tab.ordinal());
        }
    }


    public List<GhostSlotTarget> getGhostSlots() {
        List<GhostSlotTarget> targets = new ArrayList<>();
        if (this.menu.getActiveTab() != NavControllerMenu.Tab.LINKS) {
            return targets;
        }
        for (NavControllerMenu.GhostLinkSlot slot : this.menu.getGhostSlots()) {
            if (slot.isActive()) {
                targets.add(new GhostSlotTarget(
                        slot.ghostIndex,
                        this.leftPos + slot.x,
                        this.topPos + slot.y,
                        16,
                        16
                ));
            }
        }
        return targets;
    }

    public void acceptGhostItem(int ghostIndex, ItemStack stack) {
        if (this.menu.blockEntity == null) return;
        ItemStack copy = stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1);
        this.menu.blockEntity.setGhostLink(ghostIndex, copy);
        PacketDistributor.sendToServer(new SetGhostLinkPayload(
                this.menu.blockEntity.getBlockPos(),
                ghostIndex,
                copy
        ));
    }

    @Override
    protected void renderLabels(@NotNull GuiGraphics guiGraphics, int mouseX, int mouseY) {
        guiGraphics.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, GOLD_TEXT, false);
        guiGraphics.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, GOLD_TEXT, false);

        if (this.menu.getActiveTab() == NavControllerMenu.Tab.CARDS) {
            guiGraphics.drawString(this.font, "Disk", 25, 57, GOLD_TEXT, false);
            guiGraphics.drawString(this.font, "Plan", 61, 57, GOLD_TEXT, false);
        } else {
            for (int row = 0; row < OnboardNavControllerBlockEntity.CHANNEL_COUNT; row++) {
                int labelY = NavControllerMenu.GHOST_GRID_Y + row * NavControllerMenu.GHOST_ROW_STEP + 4;
                guiGraphics.drawString(this.font, OnboardNavControllerBlockEntity.CHANNEL_LABELS[row], 12, labelY, GOLD_TEXT, false);
            }
        }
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
            if (slot instanceof NavControllerMenu.GhostLinkSlot) {
                guiGraphics.fill(sx, sy, sx + 18, sy + 18, GHOST_BG);
                guiGraphics.renderOutline(sx, sy, 18, 18, GHOST_BORDER);
            } else {
                guiGraphics.fill(sx, sy, sx + 18, sy + 18, SLOT_BG);
                guiGraphics.renderOutline(sx, sy, 18, 18, SLOT_BORDER);
            }
        }

        if (this.menu.getActiveTab() == NavControllerMenu.Tab.CARDS) {
            guiGraphics.renderOutline(x + 24, y + 33, 20, 20, 0xFF55D68A); // Storage Disk
            guiGraphics.renderOutline(x + 60, y + 33, 20, 20, 0xFF4AA3FF); // Route Plan
        }
    }

    @Override
    public void render(@NotNull GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(guiGraphics, mouseX, mouseY, partialTick);
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        this.renderTooltip(guiGraphics, mouseX, mouseY);
    }
}
