package com.panda.createnavigated.menu;

import com.panda.createnavigated.network.SaveContraptionLinkPayload;
import com.panda.createnavigated.network.SaveContraptionLinkPayload.Action;
import com.panda.createnavigated.route.network.RouteNetworkNodeType;
import com.panda.createnavigated.route.network.RouteNetworkSavedData.NetworkSummary;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;

/**
 * Contraption Link configuration GUI matching NavControllerScreen's slate-blue/gold palette.
 */
public class ContraptionLinkScreen extends AbstractContainerScreen<ContraptionLinkMenu> {
    private static final int BG_DARK_BLUE = 0xFF283747;
    private static final int PANEL_BORDER = 0xFF141D26;
    private static final int SLOT_BG = 0xFF1E2B38;
    private static final int SLOT_BORDER = 0xFF476078;
    private static final int GOLD_TEXT = 0xFFE6C27A;
    private static final int GOLD_ACCENT = 0xFFD4A857;
    private static final int MUTED_TEXT = 0xFF9AA8B8;

    private static final int PANEL_WIDTH = 248;
    private static final int PANEL_HEIGHT = 204;
    private static final int VISIBLE_NETWORKS = 3;

    private EditBox nameBox;
    private int scrollOffset = 0;

    public ContraptionLinkScreen(ContraptionLinkMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = PANEL_WIDTH;
        this.imageHeight = PANEL_HEIGHT;
    }

    @Override
    protected void init() {
        super.init();
        rebuildUi();
    }

    private void rebuildUi() {
        int x = this.leftPos;
        int y = this.topPos;

        String existingName = this.menu.blockEntity != null ? this.menu.blockEntity.getNetworkName() : "";
        nameBox = new EditBox(this.font, x + 10, y + 66, 152, 16, Component.literal("Network Name"));
        nameBox.setMaxLength(48);
        nameBox.setValue(existingName);
        nameBox.setHint(Component.translatable("gui.createnavigated.contraption_link.name_hint"));
        addRenderableWidget(nameBox);

        UUID boundId = this.menu.blockEntity != null ? this.menu.blockEntity.getNetworkId() : null;

        addRenderableWidget(Button.builder(
                        Component.translatable(boundId == null
                                ? "gui.createnavigated.contraption_link.create"
                                : "gui.createnavigated.contraption_link.rename"),
                        b -> {
                            Action act = boundId == null ? Action.CREATE : Action.RENAME;
                            PacketDistributor.sendToServer(new SaveContraptionLinkPayload(
                                    this.menu.blockPos, act, boundId, nameBox.getValue().trim()));
                            onClose();
                        })
                .bounds(x + 168, y + 65, 70, 18)
                .build());

        // Existing networks quick-join list
        List<NetworkSummary> nets = this.menu.getAvailableNetworks();
        int maxScroll = Math.max(0, nets.size() - VISIBLE_NETWORKS);
        scrollOffset = Math.max(0, Math.min(scrollOffset, maxScroll));

        int rowY = y + 104;
        for (int i = 0; i < VISIBLE_NETWORKS; i++) {
            int idx = scrollOffset + i;
            if (idx >= nets.size()) break;
            NetworkSummary summary = nets.get(idx);
            boolean isCurrent = summary.id().equals(boundId);
            Button joinBtn = Button.builder(
                            Component.translatable(isCurrent
                                    ? "gui.createnavigated.contraption_link.joined"
                                    : "gui.createnavigated.contraption_link.join"),
                            b -> {
                                PacketDistributor.sendToServer(new SaveContraptionLinkPayload(
                                        this.menu.blockPos, Action.JOIN, summary.id(), summary.name()));
                                onClose();
                            })
                    .bounds(x + 186, rowY, 50, 16)
                    .build();
            joinBtn.active = !isCurrent;
            addRenderableWidget(joinBtn);
            rowY += 20;
        }

        if (nets.size() > VISIBLE_NETWORKS) {
            addRenderableWidget(Button.builder(Component.literal("^"), b -> {
                scrollOffset = Math.max(0, scrollOffset - 1);
                rebuildWidgets();
            }).bounds(x + 196, y + 164, 18, 14).build());

            addRenderableWidget(Button.builder(Component.literal("v"), b -> {
                scrollOffset = Math.min(maxScroll, scrollOffset + 1);
                rebuildWidgets();
            }).bounds(x + 218, y + 164, 18, 14).build());
        }

        // Bottom actions
        Button unlinkBtn = Button.builder(
                        Component.translatable("gui.createnavigated.contraption_link.unlink"),
                        b -> {
                            PacketDistributor.sendToServer(new SaveContraptionLinkPayload(
                                    this.menu.blockPos, Action.UNLINK, null, ""));
                            onClose();
                        })
                .bounds(x + 10, y + PANEL_HEIGHT - 24, 110, 18)
                .build();
        unlinkBtn.active = boundId != null;
        addRenderableWidget(unlinkBtn);

        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
                .bounds(x + 128, y + PANEL_HEIGHT - 24, 110, 18)
                .build());
    }

    @Override
    protected void renderBg(@NotNull GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;

        guiGraphics.fill(x, y, x + this.imageWidth, y + this.imageHeight, BG_DARK_BLUE);
        guiGraphics.renderOutline(x, y, this.imageWidth, this.imageHeight, PANEL_BORDER);
        guiGraphics.renderOutline(x + 1, y + 1, this.imageWidth - 2, this.imageHeight - 2, GOLD_ACCENT);

        guiGraphics.fill(x + 8, y + 98, x + PANEL_WIDTH - 8, y + 166, SLOT_BG);
        guiGraphics.renderOutline(x + 8, y + 98, PANEL_WIDTH - 16, 68, SLOT_BORDER);
    }

    @Override
    protected void renderLabels(@NotNull GuiGraphics guiGraphics, int mouseX, int mouseY) {
        guiGraphics.drawString(this.font, this.title, 10, 8, GOLD_TEXT, false);

        RouteNetworkNodeType hostType = this.menu.getHostType();
        Component hostLabel = hostType != null
                ? hostType.displayName()
                : Component.translatable("gui.createnavigated.contraption_link.host.none");
        guiGraphics.drawString(this.font,
                Component.translatable("gui.createnavigated.contraption_link.host_label", hostLabel),
                10, 24, MUTED_TEXT, false);

        UUID boundId = this.menu.blockEntity != null ? this.menu.blockEntity.getNetworkId() : null;
        String netDisplay;
        if (boundId == null) {
            netDisplay = "Unbound";
        } else {
            String name = this.menu.blockEntity.getNetworkName();
            String shortId = boundId.toString().substring(0, 8);
            netDisplay = name + " (" + shortId + ")";
        }
        guiGraphics.drawString(this.font,
                this.font.plainSubstrByWidth("Net: " + netDisplay, 228),
                10, 38, GOLD_TEXT, false);

        guiGraphics.drawString(this.font,
                Component.translatable("gui.createnavigated.contraption_link.name_label"),
                10, 54, MUTED_TEXT, false);

        List<NetworkSummary> nets = this.menu.getAvailableNetworks();
        guiGraphics.drawString(this.font,
                Component.translatable("gui.createnavigated.contraption_link.existing", nets.size()),
                10, 87, GOLD_TEXT, false);

        if (nets.isEmpty()) {
            guiGraphics.drawString(this.font,
                    Component.translatable("gui.createnavigated.contraption_link.existing.empty"),
                    14, 126, MUTED_TEXT, false);
        } else {
            int rowY = 108;
            for (int i = 0; i < VISIBLE_NETWORKS; i++) {
                int idx = scrollOffset + i;
                if (idx >= nets.size()) break;
                NetworkSummary s = nets.get(idx);
                String line = s.name() + " [" + s.nodeCount() + "]";
                guiGraphics.drawString(this.font, this.font.plainSubstrByWidth(line, 166), 14, rowY, GOLD_TEXT, false);
                rowY += 20;
            }
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (getFocused() instanceof EditBox box && box.isFocused()) {
            if (keyCode == 256) { // GLFW_KEY_ESCAPE
                onClose();
                return true;
            }
            if (box.keyPressed(keyCode, scanCode, modifiers) || box.canConsumeInput()) {
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void render(@NotNull GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(guiGraphics, mouseX, mouseY, partialTick);
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        this.renderTooltip(guiGraphics, mouseX, mouseY);
    }
}
