package com.panda.createnavigated.menu;

import com.panda.createnavigated.blockentity.LidarSensorBlockEntity;
import com.panda.createnavigated.network.SaveLidarConfigPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.NotNull;

public class LidarSensorScreen extends AbstractContainerScreen<LidarSensorMenu> {
    private static final int BG_DARK_BLUE = 0xFF283747;
    private static final int PANEL_BORDER = 0xFF141D26;
    private static final int GOLD_TEXT = 0xFFE6C27A;
    private static final int GOLD_ACCENT = 0xFFD4A857;
    private static final int MUTED_TEXT = 0xFF9AA8B8;

    private static final int PANEL_WIDTH = 240;
    private static final int PANEL_HEIGHT = 212;

    private EditBox frontBox;
    private EditBox backBox;
    private EditBox leftBox;
    private EditBox rightBox;
    private EditBox heightBox;
    private EditBox vertBox;
    private EditBox intervalBox;
    private boolean floorOcclusion = true;

    public LidarSensorScreen(LidarSensorMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = PANEL_WIDTH;
        this.imageHeight = PANEL_HEIGHT;
        if (menu.blockEntity != null) {
            this.floorOcclusion = menu.blockEntity.isFloorOcclusion();
        }
    }

    @Override
    protected void init() {
        super.init();
        int x = this.leftPos;
        int y = this.topPos;
        LidarSensorBlockEntity be = this.menu.blockEntity;

        frontBox = createBox(x + 168, y + 52, 58, be != null ? be.getFront() : 5);
        backBox = createBox(x + 168, y + 70, 58, be != null ? be.getBack() : 5);
        leftBox = createBox(x + 168, y + 88, 58, be != null ? be.getLeft() : 5);
        rightBox = createBox(x + 168, y + 106, 58, be != null ? be.getRight() : 5);
        heightBox = createBox(x + 168, y + 124, 58, be != null ? be.getHeight() : 3);
        vertBox = createBox(x + 168, y + 142, 58, be != null ? be.getVerticalOffset() : 0);
        intervalBox = createBox(x + 168, y + 160, 58, be != null ? be.getScanIntervalTicks() : 20);

        addRenderableWidget(Button.builder(
                Component.translatable("gui.createnavigated.lidar_sensor.floor_occlusion", floorOcclusion ? "ON" : "OFF"),
                b -> {
                    floorOcclusion = !floorOcclusion;
                    b.setMessage(Component.translatable("gui.createnavigated.lidar_sensor.floor_occlusion", floorOcclusion ? "ON" : "OFF"));
                }).bounds(x + 12, y + 159, 146, 18).build());

        addRenderableWidget(Button.builder(Component.translatable("gui.createnavigated.lidar_sensor.save"), b -> saveAndClose())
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

    private void saveAndClose() {
        PacketDistributor.sendToServer(new SaveLidarConfigPayload(
                this.menu.blockPos,
                parseIntOr(frontBox.getValue(), 5),
                parseIntOr(backBox.getValue(), 5),
                parseIntOr(leftBox.getValue(), 5),
                parseIntOr(rightBox.getValue(), 5),
                parseIntOr(heightBox.getValue(), 3),
                parseIntOr(vertBox.getValue(), 0),
                floorOcclusion,
                parseIntOr(intervalBox.getValue(), 20)
        ));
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
    }

    @Override
    protected void renderLabels(@NotNull GuiGraphics guiGraphics, int mouseX, int mouseY) {
        guiGraphics.drawString(this.font, this.title, 10, 8, GOLD_TEXT, false);

        LidarSensorBlockEntity be = this.menu.blockEntity;
        BlockPos linked = be != null ? be.getLinkedControllerPos() : null;
        String linkedText = linked != null
                ? "Ctrl: (" + linked.getX() + ", " + linked.getY() + ", " + linked.getZ() + ")"
                : "Ctrl: Unlinked";
        guiGraphics.drawString(this.font, this.font.plainSubstrByWidth(linkedText, 220), 10, 22, MUTED_TEXT, false);

        String nearestText;
        if (be != null && be.getNearestDistance() >= 0.0) {
            nearestText = String.format("Nearest: %.1fm (%d hits)", be.getNearestDistance(), be.getLastHitCount());
        } else {
            nearestText = "Nearest: Clear";
        }
        guiGraphics.drawString(this.font, this.font.plainSubstrByWidth(nearestText, 220), 10, 34, 0xFF7ED957, false);

        guiGraphics.drawString(this.font, Component.translatable("gui.createnavigated.lidar_sensor.front"), 12, 56, GOLD_TEXT, false);
        guiGraphics.drawString(this.font, Component.translatable("gui.createnavigated.lidar_sensor.back"), 12, 74, GOLD_TEXT, false);
        guiGraphics.drawString(this.font, Component.translatable("gui.createnavigated.lidar_sensor.left"), 12, 92, GOLD_TEXT, false);
        guiGraphics.drawString(this.font, Component.translatable("gui.createnavigated.lidar_sensor.right"), 12, 110, GOLD_TEXT, false);
        guiGraphics.drawString(this.font, Component.translatable("gui.createnavigated.lidar_sensor.height"), 12, 128, GOLD_TEXT, false);
        guiGraphics.drawString(this.font, Component.translatable("gui.createnavigated.lidar_sensor.vert_offset"), 12, 146, GOLD_TEXT, false);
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
