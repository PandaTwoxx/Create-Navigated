package com.panda.createnavigated.menu;

import com.panda.createnavigated.blockentity.OnboardNavControllerBlockEntity;
import com.panda.createnavigated.blockentity.OnboardNavControllerBlockEntity.RunState;
import com.panda.createnavigated.menu.RemoteContraptionControllerMenu.Tab;
import com.panda.createnavigated.network.RemoteControllerActionPayload;
import com.panda.createnavigated.route.ControlMode;
import com.panda.createnavigated.route.network.NetworkControllerSnapshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class RemoteContraptionControllerScreen extends AbstractContainerScreen<RemoteContraptionControllerMenu> {
    private static final int BG_DARK_BLUE = 0xFF283747;
    private static final int PANEL_BORDER = 0xFF141D26;
    private static final int SLOT_BG = 0xFF1E2B38;
    private static final int SLOT_BORDER = 0xFF476078;
    private static final int GOLD_TEXT = 0xFFE6C27A;
    private static final int GOLD_ACCENT = 0xFFD4A857;
    private static final int TEXT_LIGHT = 0xFFE2E8F0;
    private static final int MUTED_TEXT = 0xFF9AA8B8;
    private static final int COL_GREEN = 0xFF7ED957;
    private static final int COL_RED = 0xFFE06C75;

    private static final int LIST_X = 10;
    private static final int LIST_Y = 38;
    private static final int LIST_W = 122;
    private static final int LIST_H = 96;
    private static final int ROW_H = 24;
    private static final int VISIBLE_ROWS = 4;

    private int scroll = 0;
    private int selectedIndex = 0;
    private int driveStrength = 10;

    private Button controlTabBtn;
    private Button driveTabBtn;
    private final List<Button> controlWidgets = new ArrayList<>();
    private final List<Button> driveWidgets = new ArrayList<>();

    public RemoteContraptionControllerScreen(RemoteContraptionControllerMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.imageWidth = RemoteContraptionControllerMenu.GUI_WIDTH;
        this.imageHeight = RemoteContraptionControllerMenu.GUI_HEIGHT;
        this.inventoryLabelX = RemoteContraptionControllerMenu.INV_X;
        this.inventoryLabelY = RemoteContraptionControllerMenu.INV_Y - 10;
    }

    @Override
    protected void init() {
        super.init();
        controlWidgets.clear();
        driveWidgets.clear();

        int x = leftPos;
        int y = topPos;

        controlTabBtn = addRenderableWidget(Button.builder(Component.literal("Control"), b -> {
            menu.setActiveTab(Tab.CONTROL);
            updateTabVisibility();
        }).bounds(x + 8, y + 5, 58, 15).build());

        driveTabBtn = addRenderableWidget(Button.builder(Component.literal("Drive"), b -> {
            menu.setActiveTab(Tab.DRIVE);
            updateTabVisibility();
        }).bounds(x + 70, y + 5, 50, 15).build());

        // Control tab widgets
        controlWidgets.add(addRenderableWidget(Button.builder(Component.literal("^"), b -> {
            scroll = Math.max(0, scroll - 1);
        }).bounds(x + 10, y + 137, 26, 15).build()));

        controlWidgets.add(addRenderableWidget(Button.builder(Component.literal("v"), b -> {
            int maxScroll = Math.max(0, menu.getControllers().size() - VISIBLE_ROWS);
            scroll = Math.min(maxScroll, scroll + 1);
        }).bounds(x + 40, y + 137, 26, 15).build()));

        controlWidgets.add(addRenderableWidget(Button.builder(Component.literal("Refresh"), b -> {
            sendAction(RemoteControllerActionPayload.ACTION_REFRESH, -1, 0);
        }).bounds(x + 70, y + 137, 62, 15).build()));

        // Route transport row (selected controller)
        controlWidgets.add(addRenderableWidget(Button.builder(Component.literal("Start"), b -> {
            sendAction(RemoteControllerActionPayload.ACTION_START, -1, 0);
        }).bounds(x + 144, y + 66, 56, 16).build()));

        controlWidgets.add(addRenderableWidget(Button.builder(Component.literal("Pause"), b -> {
            sendAction(RemoteControllerActionPayload.ACTION_PAUSE, -1, 0);
        }).bounds(x + 204, y + 66, 56, 16).build()));

        controlWidgets.add(addRenderableWidget(Button.builder(Component.literal("Stop"), b -> {
            sendAction(RemoteControllerActionPayload.ACTION_STOP, -1, 0);
        }).bounds(x + 264, y + 66, 56, 16).build()));

        // Fleet actions
        controlWidgets.add(addRenderableWidget(Button.builder(Component.literal("Start All"), b -> {
            sendAction(RemoteControllerActionPayload.ACTION_START_ALL, -1, 0);
        }).bounds(x + 144, y + 85, 86, 15).build()));

        controlWidgets.add(addRenderableWidget(Button.builder(Component.literal("Stop All"), b -> {
            sendAction(RemoteControllerActionPayload.ACTION_STOP_ALL, -1, 0);
        }).bounds(x + 234, y + 85, 86, 15).build()));

        // Route Plan push/pull/broadcast next to the Route Plan slot
        controlWidgets.add(addRenderableWidget(Button.builder(Component.literal("Push"), b -> {
            sendAction(RemoteControllerActionPayload.ACTION_PUSH_PLAN, -1, 0);
        }).bounds(x + 172, y + 113, 46, 18).build()));

        controlWidgets.add(addRenderableWidget(Button.builder(Component.literal("Pull"), b -> {
            sendAction(RemoteControllerActionPayload.ACTION_PULL_PLAN, -1, 0);
        }).bounds(x + 221, y + 113, 44, 18).build()));

        controlWidgets.add(addRenderableWidget(Button.builder(Component.literal("All"), b -> {
            sendAction(RemoteControllerActionPayload.ACTION_PUSH_ALL, -1, 0);
        }).bounds(x + 268, y + 113, 52, 18).build()));

        // Drive tab widgets (timed manual override pulses)
        driveWidgets.add(addRenderableWidget(Button.builder(Component.literal("Fwd"), b -> {
            sendAction(RemoteControllerActionPayload.ACTION_DRIVE, 0, driveStrength);
        }).bounds(x + 48, y + 52, 46, 20).build()));

        driveWidgets.add(addRenderableWidget(Button.builder(Component.literal("Left"), b -> {
            sendAction(RemoteControllerActionPayload.ACTION_DRIVE, 2, driveStrength);
        }).bounds(x + 12, y + 76, 36, 20).build()));

        driveWidgets.add(addRenderableWidget(Button.builder(Component.literal("Stop"), b -> {
            sendAction(RemoteControllerActionPayload.ACTION_DRIVE, -1, 0);
        }).bounds(x + 51, y + 76, 40, 20).build()));

        driveWidgets.add(addRenderableWidget(Button.builder(Component.literal("Right"), b -> {
            sendAction(RemoteControllerActionPayload.ACTION_DRIVE, 3, driveStrength);
        }).bounds(x + 94, y + 76, 36, 20).build()));

        driveWidgets.add(addRenderableWidget(Button.builder(Component.literal("Back"), b -> {
            sendAction(RemoteControllerActionPayload.ACTION_DRIVE, 1, driveStrength);
        }).bounds(x + 48, y + 100, 46, 20).build()));

        driveWidgets.add(addRenderableWidget(Button.builder(Component.literal("Up"), b -> {
            sendAction(RemoteControllerActionPayload.ACTION_DRIVE, 4, driveStrength);
        }).bounds(x + 14, y + 126, 36, 18).build()));

        driveWidgets.add(addRenderableWidget(Button.builder(Component.literal("Dn"), b -> {
            sendAction(RemoteControllerActionPayload.ACTION_DRIVE, 5, driveStrength);
        }).bounds(x + 54, y + 126, 36, 18).build()));

        driveWidgets.add(addRenderableWidget(Button.builder(Component.literal("-"), b -> {
            driveStrength = Math.max(1, driveStrength - 1);
        }).bounds(x + 94, y + 126, 16, 18).build()));

        driveWidgets.add(addRenderableWidget(Button.builder(Component.literal("+"), b -> {
            driveStrength = Math.min(15, driveStrength + 1);
        }).bounds(x + 114, y + 126, 16, 18).build()));

        updateTabVisibility();
    }

    private void updateTabVisibility() {
        boolean onControl = menu.getActiveTab() == Tab.CONTROL;
        controlTabBtn.active = !onControl;
        driveTabBtn.active = onControl;
        for (Button b : controlWidgets) b.visible = onControl;
        for (Button b : driveWidgets) b.visible = !onControl;
    }

    private @Nullable NetworkControllerSnapshot getSelectedController() {
        List<NetworkControllerSnapshot> list = menu.getControllers();
        if (list.isEmpty()) return null;
        selectedIndex = Math.max(0, Math.min(selectedIndex, list.size() - 1));
        return list.get(selectedIndex);
    }

    private void sendAction(int action, int driveChannel, int strength) {
        NetworkControllerSnapshot sel = getSelectedController();
        BlockPos targetPos = sel != null ? sel.localPos() : BlockPos.ZERO;
        ResourceKey<Level> targetDim = sel != null ? sel.dimension() : Level.OVERWORLD;
        PacketDistributor.sendToServer(new RemoteControllerActionPayload(
                menu.blockPos, targetPos, targetDim, action, driveChannel, strength
        ));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && menu.getActiveTab() == Tab.CONTROL) {
            int lx = this.leftPos + LIST_X;
            int ly = this.topPos + LIST_Y;
            if (mouseX >= lx && mouseX < lx + LIST_W && mouseY >= ly && mouseY < ly + LIST_H) {
                int row = (int) ((mouseY - ly) / ROW_H);
                int idx = scroll + row;
                if (idx >= 0 && idx < menu.getControllers().size()) {
                    selectedIndex = idx;
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected void renderBg(@NotNull GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;

        g.fill(x, y, x + imageWidth, y + imageHeight, BG_DARK_BLUE);
        g.renderOutline(x, y, imageWidth, imageHeight, PANEL_BORDER);
        g.renderOutline(x + 1, y + 1, imageWidth - 2, imageHeight - 2, GOLD_ACCENT);

        if (menu.getActiveTab() == Tab.CONTROL) {
            // Left list panel
            g.fill(x + LIST_X, y + LIST_Y, x + LIST_X + LIST_W, y + LIST_Y + LIST_H, SLOT_BG);
            g.renderOutline(x + LIST_X, y + LIST_Y, LIST_W, LIST_H, SLOT_BORDER);

            // Right control card
            g.fill(x + 138, y + LIST_Y, x + imageWidth - 10, y + 148, SLOT_BG);
            g.renderOutline(x + 138, y + LIST_Y, imageWidth - 148, 110, SLOT_BORDER);

            List<NetworkControllerSnapshot> list = menu.getControllers();
            if (!list.isEmpty()) {
                selectedIndex = Math.max(0, Math.min(selectedIndex, list.size() - 1));
                int maxScroll = Math.max(0, list.size() - VISIBLE_ROWS);
                scroll = Math.max(0, Math.min(scroll, maxScroll));
                for (int i = 0; i < VISIBLE_ROWS; i++) {
                    int idx = scroll + i;
                    if (idx >= list.size()) break;
                    int ry = y + LIST_Y + i * ROW_H;
                    if (idx == selectedIndex) {
                        g.fill(x + LIST_X + 1, ry + 1, x + LIST_X + LIST_W - 1, ry + ROW_H - 1, 0xFF33475B);
                        g.renderOutline(x + LIST_X + 1, ry + 1, LIST_W - 2, ROW_H - 2, GOLD_ACCENT);
                    }
                    g.fill(x + LIST_X + 6, ry + 9, x + LIST_X + 11, ry + 14, statusColor(list.get(idx)));
                }
            }
        } else {
            // Drive tab cards
            g.fill(x + 10, y + LIST_Y, x + 132, y + 148, SLOT_BG);
            g.renderOutline(x + 10, y + LIST_Y, 122, 110, SLOT_BORDER);

            g.fill(x + 138, y + LIST_Y, x + imageWidth - 10, y + 148, SLOT_BG);
            g.renderOutline(x + 138, y + LIST_Y, imageWidth - 148, 110, SLOT_BORDER);

            NetworkControllerSnapshot sel = getSelectedController();
            if (sel != null && sel.loaded()) {
                int barStartX = x + 206;
                int barMaxW = 94;
                int barY = y + 66;
                for (int ch = 0; ch < OnboardNavControllerBlockEntity.CHANNEL_COUNT; ch++) {
                    int strength = sel.channelPowers()[ch];
                    int fillW = (int) Math.round((strength / 15.0) * barMaxW);
                    g.fill(barStartX, barY, barStartX + barMaxW, barY + 8, 0xFF111922);
                    if (fillW > 0) {
                        g.fill(barStartX, barY, barStartX + fillW, barY + 8, ch >= 2 && ch <= 3 ? GOLD_ACCENT : COL_GREEN);
                    }
                    barY += 12;
                }
            }
        }

        // Draw active container slots
        for (Slot slot : menu.slots) {
            if (!slot.isActive()) continue;
            int sx = x + slot.x - 1;
            int sy = y + slot.y - 1;
            g.fill(sx, sy, sx + 18, sy + 18, SLOT_BG);
            g.renderOutline(sx, sy, 18, 18, slot.index == 0 ? GOLD_ACCENT : SLOT_BORDER);
        }
    }

    @Override
    protected void renderLabels(@NotNull GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, font.plainSubstrByWidth(title.getString(), 196), 126, 8, GOLD_TEXT, false);
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, MUTED_TEXT, false);

        UUID netId = menu.getNetworkId();
        String netLine;
        int netColor;
        if (netId == null) {
            netLine = "No Contraption Link attached";
            netColor = COL_RED;
        } else {
            String name = menu.getNetworkName().isBlank() ? netId.toString().substring(0, 8) : menu.getNetworkName();
            netLine = "Net: " + name + " (" + menu.getControllers().size() + " controllers)";
            netColor = GOLD_TEXT;
        }
        g.drawString(font, font.plainSubstrByWidth(netLine, imageWidth - 20), 10, 24, netColor, false);

        NetworkControllerSnapshot sel = getSelectedController();
        if (menu.getActiveTab() == Tab.CONTROL) {
            List<NetworkControllerSnapshot> list = menu.getControllers();
            if (list.isEmpty()) {
                g.drawString(font, "None", LIST_X + 46, LIST_Y + 44, MUTED_TEXT, false);
            } else {
                for (int i = 0; i < VISIBLE_ROWS; i++) {
                    int idx = scroll + i;
                    if (idx >= list.size()) break;
                    NetworkControllerSnapshot snap = list.get(idx);
                    int ry = LIST_Y + i * ROW_H;
                    g.drawString(font, font.plainSubstrByWidth(snap.shortLabel(), LIST_W - 20), LIST_X + 15, ry + 3, idx == selectedIndex ? GOLD_TEXT : TEXT_LIGHT, false);
                    String sub = snap.loaded()
                            ? statusLabel(snap.runState()) + " " + Math.min(snap.stepIndex() + 1, Math.max(1, snap.stepCount())) + "/" + snap.stepCount()
                            : "Unloaded";
                    g.drawString(font, font.plainSubstrByWidth(sub, LIST_W - 20), LIST_X + 15, ry + 13, MUTED_TEXT, false);
                }
            }

            if (sel != null) {
                g.drawString(font, font.plainSubstrByWidth("Target: " + sel.shortLabel(), 176), 144, 43, GOLD_TEXT, false);
                String statusLine = sel.loaded()
                        ? statusLabel(sel.runState()) + " · " + sel.currentStepSummary()
                        : "Chunk unloaded";
                g.drawString(font, font.plainSubstrByWidth(statusLine, 176), 144, 54, statusColor(sel), false);
            } else {
                g.drawString(font, "No controller selected", 144, 46, MUTED_TEXT, false);
            }
            g.drawString(font, "Route Plan Transfer", 144, 103, GOLD_TEXT, false);
            g.drawString(font, "Slot -> Push / Pull / All", 144, 136, MUTED_TEXT, false);
        } else {
            g.drawString(font, "Manual Drive (" + driveStrength + ")", 16, 42, GOLD_TEXT, false);
            if (sel == null) {
                g.drawString(font, "No target", 144, 46, MUTED_TEXT, false);
            } else {
                g.drawString(font, font.plainSubstrByWidth("Target: " + sel.shortLabel(), 176), 144, 42, GOLD_TEXT, false);
                g.drawString(font, sel.loaded() ? statusLabel(sel.runState()) : "Chunk unloaded", 144, 53, statusColor(sel), false);
                if (sel.loaded()) {
                    String[] labels = sel.controlMode() == ControlMode.PLANE
                            ? OnboardNavControllerBlockEntity.PLANE_CHANNEL_LABELS
                            : OnboardNavControllerBlockEntity.CHANNEL_LABELS;
                    int ly = 66;
                    for (int ch = 0; ch < OnboardNavControllerBlockEntity.CHANNEL_COUNT; ch++) {
                        g.drawString(font, font.plainSubstrByWidth(labels[ch], 60), 144, ly, MUTED_TEXT, false);
                        g.drawString(font, String.valueOf(sel.channelPowers()[ch]), 304, ly, TEXT_LIGHT, false);
                        ly += 12;
                    }
                }
            }
        }
    }

    private static int statusColor(NetworkControllerSnapshot snap) {
        if (!snap.loaded()) return COL_RED;
        return switch (snap.runState()) {
            case RUNNING -> COL_GREEN;
            case PAUSED -> GOLD_TEXT;
            case STOPPED -> MUTED_TEXT;
        };
    }

    private static String statusLabel(RunState state) {
        return switch (state) {
            case RUNNING -> "Running";
            case PAUSED -> "Paused";
            case STOPPED -> "Stopped";
        };
    }

    @Override
    public void render(@NotNull GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g, mouseX, mouseY, partialTick);
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
    }
}
