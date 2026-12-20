package com.panda.createnavigated.menu;

import com.panda.createnavigated.blockentity.CameraSensorBlockEntity;
import com.panda.createnavigated.network.SaveCameraConfigPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.NotNull;

public class CameraSensorScreen extends AbstractContainerScreen<CameraSensorMenu> {
    private static final int BG_DARK_BLUE = 0xFF283747;
    private static final int PANEL_BORDER = 0xFF141D26;
    private static final int GOLD_TEXT = 0xFFE6C27A;
    private static final int GOLD_ACCENT = 0xFFD4A857;
    private static final int MUTED_TEXT = 0xFF9AA8B8;

    private static final int PANEL_WIDTH = 224;
    private static final int PANEL_HEIGHT = 188;

    private EditBox widthBox;
    private EditBox heightBox;
    private EditBox depthBox;
    private EditBox latBox;
    private EditBox vertBox;
    private EditBox intervalBox;
    private boolean floorOcclusion = true;

    public CameraSensorScreen(CameraSensorMenu menu, Inventory playerInventory, Component title) {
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
        CameraSensorBlockEntity be = this.menu.blockEntity;

        widthBox = createBox(x + 148, y + 40, 60, be != null ? be.getWidth() : 5);
        heightBox = createBox(x + 148, y + 59, 60, be != null ? be.getHeight() : 5);
        depthBox = createBox(x + 148, y + 78, 60, be != null ? be.getDepth() : 8);
        latBox = createBox(x + 148, y + 97, 60, be != null ? be.getLateralOffset() : 0);
        vertBox = createBox(x + 148, y + 116, 60, be != null ? be.getVerticalOffset() : 0);
        intervalBox = createBox(x + 148, y + 135, 60, be != null ? be.getScanIntervalTicks() : 20);

        addRenderableWidget(Button.builder(
                Component.translatable("gui.createnavigated.camera_sensor.floor_occlusion", floorOcclusion ? "ON" : "OFF"),
                b -> {
                    floorOcclusion = !floorOcclusion;
                    b.setMessage(Component.translatable("gui.createnavigated.camera_sensor.floor_occlusion", floorOcclusion ? "ON" : "OFF"));
                }).bounds(x + 12, y + 134, 128, 18).build());

        addRenderableWidget(Button.builder(Component.translatable("gui.createnavigated.camera_sensor.save"), b -> saveAndClose())
                .bounds(x + 12, y + PANEL_HEIGHT - 24, 96, 18)
                .build());

        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose())
                .bounds(x + 116, y + PANEL_HEIGHT - 24, 96, 18)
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
        PacketDistributor.sendToServer(new SaveCameraConfigPayload(
                this.menu.blockPos,
                parseIntOr(widthBox.getValue(), 5),
                parseIntOr(heightBox.getValue(), 5),
                parseIntOr(depthBox.getValue(), 8),
                parseIntOr(latBox.getValue(), 0),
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

        BlockPos linked = this.menu.blockEntity != null ? this.menu.blockEntity.getLinkedControllerPos() : null;
        String linkedText = linked != null
                ? "Ctrl: (" + linked.getX() + ", " + linked.getY() + ", " + linked.getZ() + ")"
                : "Ctrl: Unlinked";
        guiGraphics.drawString(this.font, this.font.plainSubstrByWidth(linkedText, 204), 10, 22, MUTED_TEXT, false);

        guiGraphics.drawString(this.font, Component.translatable("gui.createnavigated.camera_sensor.width"), 12, 44, GOLD_TEXT, false);
        guiGraphics.drawString(this.font, Component.translatable("gui.createnavigated.camera_sensor.height"), 12, 63, GOLD_TEXT, false);
        guiGraphics.drawString(this.font, Component.translatable("gui.createnavigated.camera_sensor.depth"), 12, 82, GOLD_TEXT, false);
        guiGraphics.drawString(this.font, Component.translatable("gui.createnavigated.camera_sensor.lat_offset"), 12, 101, GOLD_TEXT, false);
        guiGraphics.drawString(this.font, Component.translatable("gui.createnavigated.camera_sensor.vert_offset"), 12, 120, GOLD_TEXT, false);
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
