package com.panda.createnavigated.menu;

import com.panda.createnavigated.blockentity.OnboardNavControllerBlockEntity;
import com.panda.createnavigated.blockentity.OnboardNavControllerBlockEntity.RunState;
import com.panda.createnavigated.menu.NavControllerMenu.GhostLinkSlot;
import com.panda.createnavigated.menu.NavControllerMenu.Tab;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

public class NavControllerScreen extends AbstractContainerScreen<NavControllerMenu> {

    private static final int COL_BG = 0xFF242A33;
    private static final int COL_BORDER = 0xFF4A5568;
    private static final int COL_PANEL = 0xFF2E3642;
    private static final int COL_SLOT_BG = 0xFF1B2028;
    private static final int COL_GOLD = 0xFFE6C36A;
    private static final int COL_TEXT = 0xFFE2E8F0;
    private static final int COL_MUTED = 0xFF94A3B8;

    private Button cardsTabBtn;
    private Button linksTabBtn;
    private Button startButton;
    private Button pauseButton;
    private Button stopButton;
    private final Button[] addPairButtons = new Button[OnboardNavControllerBlockEntity.CHANNEL_COUNT];
    private final Button[] removePairButtons = new Button[OnboardNavControllerBlockEntity.CHANNEL_COUNT];

    public NavControllerScreen(NavControllerMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.imageWidth = NavControllerMenu.GUI_WIDTH;
        this.imageHeight = NavControllerMenu.GUI_HEIGHT;
        this.inventoryLabelX = NavControllerMenu.INV_X;
        this.inventoryLabelY = NavControllerMenu.INV_Y - 10;
    }

    @Override
    protected void init() {
        super.init();

        // Tab buttons (synced via clickMenuButton so server isActive() stays accurate)
        cardsTabBtn = addRenderableWidget(
                Button.builder(Component.literal("Cards"), b -> sendMenuButton(NavControllerMenu.TAB_CARDS))
                        .bounds(leftPos + 8, topPos + 6, 54, 16)
                        .build()
        );
        linksTabBtn = addRenderableWidget(
                Button.builder(Component.literal("Links"), b -> sendMenuButton(NavControllerMenu.TAB_LINKS))
                        .bounds(leftPos + 66, topPos + 6, 54, 16)
                        .build()
        );

        // Route transport controls (Cards tab)
        int btnW = 62;
        int gap = 8;
        int rowX = leftPos + (imageWidth - (btnW * 3 + gap * 2)) / 2;
        int btnY = topPos + 104;
        startButton = addRenderableWidget(
                Button.builder(Component.literal("Start"), b -> sendMenuButton(NavControllerMenu.BTN_START))
                        .bounds(rowX, btnY, btnW, 18)
                        .build()
        );
        pauseButton = addRenderableWidget(
                Button.builder(Component.literal("Pause"), b -> sendMenuButton(NavControllerMenu.BTN_PAUSE))
                        .bounds(rowX + btnW + gap, btnY, btnW, 18)
                        .build()
        );
        stopButton = addRenderableWidget(
                Button.builder(Component.literal("Stop"), b -> sendMenuButton(NavControllerMenu.BTN_STOP))
                        .bounds(rowX + (btnW + gap) * 2, btnY, btnW, 18)
                        .build()
        );

        // Per-channel "-" / "+" buttons (Links tab)
        for (int ch = 0; ch < OnboardNavControllerBlockEntity.CHANNEL_COUNT; ch++) {
            final int channel = ch;
            int rowY = topPos + NavControllerMenu.LINKS_START_Y + ch * NavControllerMenu.LINKS_ROW_HEIGHT + 1;
            removePairButtons[ch] = addRenderableWidget(
                    Button.builder(Component.literal("-"), b -> sendMenuButton(NavControllerMenu.BTN_REMOVE_PAIR_BASE + channel))
                            .bounds(leftPos + 232, rowY, 12, 14)
                            .build()
            );
            addPairButtons[ch] = addRenderableWidget(
                    Button.builder(Component.literal("+"), b -> sendMenuButton(NavControllerMenu.BTN_ADD_PAIR_BASE + channel))
                            .bounds(leftPos + 246, rowY, 12, 14)
                            .build()
            );
        }

        updateWidgetStates();
    }

    private void sendMenuButton(int buttonId) {
        if (buttonId == NavControllerMenu.TAB_CARDS) {
            menu.setActiveTab(Tab.CARDS);
            updateWidgetStates();
        } else if (buttonId == NavControllerMenu.TAB_LINKS) {
            menu.setActiveTab(Tab.LINKS);
            updateWidgetStates();
        }
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, buttonId);
        }
    }

    public void acceptGhostIngredient(GhostLinkSlot slot, ItemStack stack) {
        menu.acceptGhostItem(slot, stack);
    }

    private void updateWidgetStates() {
        boolean onCards = menu.getActiveTab() == Tab.CARDS;
        cardsTabBtn.active = !onCards;
        linksTabBtn.active = onCards;

        RunState state = menu.getRunState();
        startButton.visible = onCards;
        pauseButton.visible = onCards;
        stopButton.visible = onCards;
        startButton.active = state != RunState.RUNNING;
        pauseButton.active = state == RunState.RUNNING;
        stopButton.active = state != RunState.STOPPED;

        for (int ch = 0; ch < OnboardNavControllerBlockEntity.CHANNEL_COUNT; ch++) {
            int count = menu.getPairCount(ch);
            removePairButtons[ch].visible = !onCards;
            addPairButtons[ch].visible = !onCards;
            removePairButtons[ch].active = count > 1;
            addPairButtons[ch].active = count < OnboardNavControllerBlockEntity.MAX_PAIRS_PER_CHANNEL;
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        updateWidgetStates();
    }

    @Override
    protected void renderBg(@NotNull GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        // Outer shell
        g.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, COL_BG);
        g.renderOutline(leftPos, topPos, imageWidth, imageHeight, COL_BORDER);
        // Gold top accent rule
        g.fill(leftPos + 1, topPos + 1, leftPos + imageWidth - 1, topPos + 2, COL_GOLD);

        // Content card
        g.fill(leftPos + 6, topPos + 25, leftPos + imageWidth - 6, topPos + 137, COL_PANEL);
        g.renderOutline(leftPos + 6, topPos + 25, imageWidth - 12, 112, COL_BORDER);

        // Draw active slot frames
        for (Slot slot : menu.slots) {
            if (!slot.isActive()) continue;
            int sx = leftPos + slot.x - 1;
            int sy = topPos + slot.y - 1;
            g.fill(sx, sy, sx + 18, sy + 18, COL_SLOT_BG);
            g.renderOutline(sx, sy, 18, 18, slot instanceof GhostLinkSlot ? 0xFF6B5B33 : COL_BORDER);
        }

        // Pair dividers on Links tab
        if (menu.getActiveTab() == Tab.LINKS) {
            for (int ch = 0; ch < OnboardNavControllerBlockEntity.CHANNEL_COUNT; ch++) {
                int count = menu.getPairCount(ch);
                int rowY = topPos + NavControllerMenu.LINKS_START_Y + ch * NavControllerMenu.LINKS_ROW_HEIGHT;
                for (int pair = 1; pair < count; pair++) {
                    int divX = leftPos + NavControllerMenu.LINKS_START_X + pair * NavControllerMenu.LINKS_PAIR_STRIDE - 3;
                    g.fill(divX, rowY + 2, divX + 1, rowY + 14, COL_BORDER);
                }
            }
        }
    }

    @Override
    protected void renderLabels(@NotNull GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, font.plainSubstrByWidth(title.getString(), imageWidth - 134), 126, 10, COL_GOLD, false);
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, COL_MUTED, false);

        if (menu.getActiveTab() == Tab.CARDS) {
            g.drawString(font, "Storage Disk", NavControllerMenu.CARDS_DISK_X - 20, NavControllerMenu.CARDS_SLOT_Y - 12, COL_TEXT, false);
            g.drawString(font, "Route Plan", NavControllerMenu.CARDS_PLAN_X - 18, NavControllerMenu.CARDS_SLOT_Y - 12, COL_TEXT, false);

            RunState state = menu.getRunState();
            String statusText = switch (state) {
                case STOPPED -> "Stopped";
                case RUNNING -> "Running (Step " + (menu.getCurrentStepIndex() + 1) + ")";
                case PAUSED -> "Paused (Step " + (menu.getCurrentStepIndex() + 1) + ")";
            };
            int statusColor = switch (state) {
                case STOPPED -> COL_MUTED;
                case RUNNING -> 0xFF7ED957;
                case PAUSED -> COL_GOLD;
            };
            int textW = font.width("Status: " + statusText);
            g.drawString(font, "Status: " + statusText, (imageWidth - textW) / 2, 86, statusColor, false);
        } else {
            OnboardNavControllerBlockEntity be = menu.getBlockEntity();
            for (int ch = 0; ch < OnboardNavControllerBlockEntity.CHANNEL_COUNT; ch++) {
                String label = be != null
                        ? be.getChannelLabel(ch)
                        : OnboardNavControllerBlockEntity.CHANNEL_LABELS[ch];
                int y = NavControllerMenu.LINKS_START_Y + ch * NavControllerMenu.LINKS_ROW_HEIGHT + 4;
                g.drawString(font, label, 10, y, COL_TEXT, false);
            }
        }
    }

    @Override
    public void render(@NotNull GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g, mouseX, mouseY, partialTick);
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
    }
}
