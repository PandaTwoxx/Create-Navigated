package com.panda.createnavigated.menu;

import com.panda.createnavigated.blockentity.RadarSensorBlockEntity;
import com.panda.createnavigated.network.SaveRadarConfigPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.NotNull;

public class RadarSensorScreen extends AbstractContainerScreen<RadarSensorMenu> {
    private static final int BG_DARK_BLUE = 0xFF283747;
    private static final int PANEL_BORDER = 0xFF141D26;
    private static final int SLOT_BG = 0xFF1E2B38;
    private static final int SLOT_BORDER = 0xFF476078;
    private static final int GOLD_TEXT = 0xFFE6C27A;
    private static final int GOLD_ACCENT = 0xFFD4A857;
    private static final int MUTED_TEXT = 0xFF9AA8B8;

    private static final int PANEL_WIDTH = 240;
    private static final int PANEL_HEIGHT = 186;

    private EditBox rangeBox;
    private EditBox intervalBox;
    private boolean autoLock = true;

    public RadarSensorScreen(RadarSensorMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = PANEL_WIDTH;
        this.imageHeight = PANEL_HEIGHT;
        if (menu.blockEntity != null) {
            this.autoLock = menu.blockEntity.isAutoLock();
        }
    }

    @Override
    protected void init() {
        super.init();
        int x = this.leftPos;
        int y = this.topPos;
        RadarSensorBlockEntity be = this.menu.blockEntity;

        rangeBox = createBox(x + 168, y + 76, 58, be != null ? be.getRange() : RadarSensorBlockEntity.MAX_RANGE);
        intervalBox = createBox(x + 168, y + 95, 58, be != null ? be.getScanIntervalTicks() : 5);

        addRenderableWidget(Button.builder(
                Component.translatable("gui.createnavigated.radar_sensor.auto_lock", autoLock ? "ON" : "OFF"),
                b -> {
                    autoLock = !autoLock;
                    b.setMessage(Component.translatable("gui.createnavigated.radar_sensor.auto_lock", autoLock ? "ON" : "OFF"));
                }).bounds(x + 12, y + 114, 216, 18).build());

        addRenderableWidget(Button.builder(
                Component.translatable("gui.createnavigated.radar_sensor.lock"),
                b -> sendAction(SaveRadarConfigPayload.ACTION_LOCK))
                .bounds(x + 12, y + 136, 104, 18)
                .build());

        addRenderableWidget(Button.builder(
                Component.translatable("gui.createnavigated.radar_sensor.clear"),
                b -> sendAction(SaveRadarConfigPayload.ACTION_CLEAR))
                .bounds(x + 124, y + 136, 104, 18)
                .build());

        addRenderableWidget(Button.builder(Component.translatable("gui.createnavigated.radar_sensor.save"), b -> saveAndClose())
                .bounds(x + 12, y + PANEL_HEIGHT - 24, 104, 18)
                .build());

        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose())
                .bounds(x + 124, y + PANEL_HEIGHT - 24, 104, 18)
                .build());
    }

    private EditBox createBox(int x, int y, int width, int value) {
        EditBox box = new EditBox(this.font, x, y, width, 15, Component.literal("Val"));
        box.setMaxLength(5);
        box.setValue(String.valueOf(value));
        addRenderableWidget(box);
        return box;
    }

    private void sendAction(int action) {
        PacketDistributor.sendToServer(new SaveRadarConfigPayload(
                this.menu.blockPos,
                parseIntOr(rangeBox.getValue(), RadarSensorBlockEntity.MAX_RANGE),
                autoLock,
                parseIntOr(intervalBox.getValue(), 5),
                action
        ));
    }

    private void saveAndClose() {
        sendAction(SaveRadarConfigPayload.ACTION_SAVE);
        onClose();
    }

    private static int parseIntOr(String raw, int fallback) {
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    @Override
    protected void renderBg(@NotNull GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;
        guiGraphics.fill(x, y, x + PANEL_WIDTH, y + PANEL_HEIGHT, BG_DARK_BLUE);
        guiGraphics.renderOutline(x, y, PANEL_WIDTH, PANEL_HEIGHT, PANEL_BORDER);
        guiGraphics.renderOutline(x + 1, y + 1, PANEL_WIDTH - 2, PANEL_HEIGHT - 2, GOLD_ACCENT);

        // Status card for locked Sable entity
        guiGraphics.fill(x + 10, y + 34, x + PANEL_WIDTH - 10, y + 70, SLOT_BG);
        guiGraphics.renderOutline(x + 10, y + 34, PANEL_WIDTH - 20, 36, SLOT_BORDER);
    }

    @Override
    protected void renderLabels(@NotNull GuiGraphics guiGraphics, int mouseX, int mouseY) {
        guiGraphics.drawString(this.font, this.title, 10, 8, GOLD_TEXT, false);

        RadarSensorBlockEntity be = this.menu.blockEntity;
        BlockPos linked = be != null ? be.getLinkedControllerPos() : null;
        String linkedText = linked != null
                ? "Ctrl: (" + linked.getX() + ", " + linked.getY() + ", " + linked.getZ() + ")"
                : "Ctrl: Unlinked";
        guiGraphics.drawString(this.font, this.font.plainSubstrByWidth(linkedText, 220), 10, 21, MUTED_TEXT, false);

        if (be != null && be.hasLockedTarget() && be.getTargetPos() != null) {
            Vec3 tp = be.getTargetPos();
            String name = be.getTargetName().isBlank() ? "SubLevel" : be.getTargetName();
            String line1 = String.format("Locked: %s (%.1fm)", name, be.getTargetDistance());
            String line2 = String.format("Pos: (%.0f, %.0f, %.0f)", tp.x, tp.y, tp.z);
            guiGraphics.drawString(this.font, this.font.plainSubstrByWidth(line1, 212), 14, 40, 0xFF7ED957, false);
            guiGraphics.drawString(this.font, this.font.plainSubstrByWidth(line2, 212), 14, 54, MUTED_TEXT, false);
        } else {
            String status = (be != null && be.isAutoLock()) ? "Status: Scanning forward ray..." : "Status: No target locked";
            guiGraphics.drawString(this.font, status, 14, 47, MUTED_TEXT, false);
        }

        guiGraphics.drawString(this.font, Component.translatable("gui.createnavigated.radar_sensor.range"), 12, 80, GOLD_TEXT, false);
        guiGraphics.drawString(this.font, Component.translatable("gui.createnavigated.radar_sensor.interval"), 12, 99, GOLD_TEXT, false);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (getFocused() instanceof EditBox box && box.isFocused()) {
            if (keyCode == 256) {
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
