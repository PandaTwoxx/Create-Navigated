package com.panda.createnavigated.menu;

import com.panda.createnavigated.blockentity.OnboardNavControllerBlockEntity;
import com.panda.createnavigated.blockentity.OnboardNavControllerBlockEntity.RunState;
import com.panda.createnavigated.network.RequestNetworkSyncPayload;
import com.panda.createnavigated.route.ControlMode;
import com.panda.createnavigated.route.network.NetworkControllerSnapshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;

public class RouteDisplayScreen extends AbstractContainerScreen<RouteDisplayMenu> {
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

    private static final int PANEL_WIDTH = 336;
    private static final int PANEL_HEIGHT = 220;
    private static final int LIST_X = 10;
    private static final int LIST_Y = 38;
    private static final int LIST_W = 122;
    private static final int LIST_H = 148;
    private static final int ROW_H = 24;
    private static final int VISIBLE_ROWS = 6;

    private int scroll = 0;
    private int selectedIndex = 0;

    public RouteDisplayScreen(RouteDisplayMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = PANEL_WIDTH;
        this.imageHeight = PANEL_HEIGHT;
    }

    @Override
    protected void init() {
        super.init();
        int x = this.leftPos;
        int y = this.topPos;

        addRenderableWidget(Button.builder(Component.literal("^"), b -> {
            scroll = Math.max(0, scroll - 1);
        }).bounds(x + 10, y + 190, 26, 18).build());

        addRenderableWidget(Button.builder(Component.literal("v"), b -> {
            int maxScroll = Math.max(0, menu.getControllers().size() - VISIBLE_ROWS);
            scroll = Math.min(maxScroll, scroll + 1);
        }).bounds(x + 40, y + 190, 26, 18).build());

        addRenderableWidget(Button.builder(
                Component.translatable("gui.createnavigated.route_display.refresh"),
                b -> PacketDistributor.sendToServer(new RequestNetworkSyncPayload(menu.blockPos)))
                .bounds(x + 70, y + 190, 62, 18).build());

        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose())
                .bounds(x + PANEL_WIDTH - 82, y + 190, 72, 18).build());
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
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
        int x = this.leftPos;
        int y = this.topPos;

        g.fill(x, y, x + PANEL_WIDTH, y + PANEL_HEIGHT, BG_DARK_BLUE);
        g.renderOutline(x, y, PANEL_WIDTH, PANEL_HEIGHT, PANEL_BORDER);
        g.renderOutline(x + 1, y + 1, PANEL_WIDTH - 2, PANEL_HEIGHT - 2, GOLD_ACCENT);

        // Left contraption list card
        g.fill(x + LIST_X, y + LIST_Y, x + LIST_X + LIST_W, y + LIST_Y + LIST_H, SLOT_BG);
        g.renderOutline(x + LIST_X, y + LIST_Y, LIST_W, LIST_H, SLOT_BORDER);

        // Right detail card
        int dx = x + 138;
        int dw = PANEL_WIDTH - 148;
        g.fill(dx, y + LIST_Y, dx + dw, y + LIST_Y + LIST_H, SLOT_BG);
        g.renderOutline(dx, y + LIST_Y, dw, LIST_H, SLOT_BORDER);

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
                NetworkControllerSnapshot snap = list.get(idx);
                int dotColor = statusColor(snap);
                g.fill(x + LIST_X + 6, ry + 9, x + LIST_X + 11, ry + 14, dotColor);
            }

            // Channel power bars for selected contraption
            NetworkControllerSnapshot sel = list.get(selectedIndex);
            if (sel.loaded()) {
                int barStartX = dx + 68;
                int barMaxW = 92;
                int barY = y + 110;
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
    }

    @Override
    protected void renderLabels(@NotNull GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, 10, 8, GOLD_TEXT, false);

        UUID netId = menu.getNetworkId();
        String netLabel;
        int netColor = MUTED_TEXT;
        if (netId == null) {
            netLabel = "No Contraption Link attached";
            netColor = COL_RED;
        } else {
            String name = menu.getNetworkName().isBlank() ? netId.toString().substring(0, 8) : menu.getNetworkName();
            netLabel = "Net: " + name + " (" + menu.getControllers().size() + " controllers)";
            netColor = GOLD_TEXT;
        }
        g.drawString(font, font.plainSubstrByWidth(netLabel, PANEL_WIDTH - 20), 10, 22, netColor, false);

        List<NetworkControllerSnapshot> list = menu.getControllers();
        if (list.isEmpty()) {
            g.drawString(font, "None", LIST_X + 46, LIST_Y + 68, MUTED_TEXT, false);
            String msg = netId == null
                    ? "Attach a Contraption Link"
                    : "No Nav Controllers on network";
            g.drawString(font, msg, 148, 108, MUTED_TEXT, false);
            return;
        }

        for (int i = 0; i < VISIBLE_ROWS; i++) {
            int idx = scroll + i;
            if (idx >= list.size()) break;
            NetworkControllerSnapshot snap = list.get(idx);
            int ry = LIST_Y + i * ROW_H;
            String label = font.plainSubstrByWidth(snap.shortLabel(), LIST_W - 20);
            String sub = snap.loaded()
                    ? statusLabel(snap.runState()) + " " + Math.min(snap.stepIndex() + 1, Math.max(1, snap.stepCount())) + "/" + snap.stepCount()
                    : "Unloaded";
            g.drawString(font, label, LIST_X + 15, ry + 3, idx == selectedIndex ? GOLD_TEXT : TEXT_LIGHT, false);
            g.drawString(font, font.plainSubstrByWidth(sub, LIST_W - 20), LIST_X + 15, ry + 13, MUTED_TEXT, false);
        }

        selectedIndex = Math.max(0, Math.min(selectedIndex, list.size() - 1));
        NetworkControllerSnapshot sel = list.get(selectedIndex);
        int dx = 144;
        g.drawString(font, "Pos: " + sel.shortLabel() + " [" + sel.dimensionShortName() + "]", dx, 44, GOLD_TEXT, false);

        if (!sel.loaded()) {
            g.drawString(font, "Status: Chunk unloaded", dx, 60, COL_RED, false);
            return;
        }

        g.drawString(font, "Status: " + statusLabel(sel.runState()) + "  |  " + sel.mode().getSerializedName().toUpperCase() + " · " + sel.controlMode().getSerializedName(), dx, 56, statusColor(sel), false);
        String stepLine = sel.stepCount() > 0
                ? "Step " + (Math.min(sel.stepIndex() + 1, sel.stepCount())) + "/" + sel.stepCount() + ": " + sel.currentStepSummary()
                : sel.currentStepSummary();
        g.drawString(font, font.plainSubstrByWidth(stepLine, 176), dx, 69, TEXT_LIGHT, false);

        String mapLine = "Map: " + sel.mapEntries() + " blks";
        String radarLine = sel.radarTargetName().isBlank() ? "Radar: --" : "Radar: " + sel.radarTargetName();
        g.drawString(font, font.plainSubstrByWidth(mapLine, 86), dx, 82, MUTED_TEXT, false);
        g.drawString(font, font.plainSubstrByWidth(radarLine, 92), dx + 86, 82, sel.radarTargetName().isBlank() ? MUTED_TEXT : COL_GREEN, false);

        g.drawString(font, "Channels", dx, 97, GOLD_TEXT, false);
        String[] labels = sel.controlMode() == ControlMode.PLANE
                ? OnboardNavControllerBlockEntity.PLANE_CHANNEL_LABELS
                : OnboardNavControllerBlockEntity.CHANNEL_LABELS;
        int ly = 110;
        for (int ch = 0; ch < OnboardNavControllerBlockEntity.CHANNEL_COUNT; ch++) {
            g.drawString(font, font.plainSubstrByWidth(labels[ch], 60), dx, ly, MUTED_TEXT, false);
            g.drawString(font, String.valueOf(sel.channelPowers()[ch]), dx + 160, ly, TEXT_LIGHT, false);
            ly += 12;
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
