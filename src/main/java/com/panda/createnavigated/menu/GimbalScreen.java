package com.panda.createnavigated.menu;

import com.panda.createnavigated.blockentity.GimbalBlockEntity;
import com.panda.createnavigated.blockentity.GimbalBlockEntity.AimMode;
import com.panda.createnavigated.network.SaveGimbalConfigPayload;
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

public class GimbalScreen extends AbstractContainerScreen<GimbalMenu> {
    private static final int BG_DARK_BLUE = 0xFF283747;
    private static final int PANEL_BORDER = 0xFF141D26;
    private static final int SLOT_BG = 0xFF1E2B38;
    private static final int SLOT_BORDER = 0xFF476078;
    private static final int GOLD_TEXT = 0xFFE6C27A;
    private static final int GOLD_ACCENT = 0xFFD4A857;
    private static final int TEXT_LIGHT = 0xFFE2E8F0;
    private static final int MUTED_TEXT = 0xFF9AA8B8;
    private static final int COL_GREEN = 0xFF7ED957;

    private static final int PANEL_WIDTH = 256;
    private static final int PANEL_HEIGHT = 224;

    private AimMode aimMode = AimMode.AUTO_CONTROLLER;
    private boolean ballisticLead = true;
    private boolean applyTorque = true;

    private EditBox manualXBox;
    private EditBox manualYBox;
    private EditBox manualZBox;
    private EditBox toleranceBox;
    private EditBox gainBox;

    public GimbalScreen(GimbalMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = PANEL_WIDTH;
        this.imageHeight = PANEL_HEIGHT;
        if (menu.blockEntity != null) {
            this.aimMode = menu.blockEntity.getAimMode();
            this.ballisticLead = menu.blockEntity.isBallisticLead();
            this.applyTorque = menu.blockEntity.isApplyTorque();
        }
    }

    @Override
    protected void init() {
        super.init();
        int x = leftPos;
        int y = topPos;
        GimbalBlockEntity be = menu.blockEntity;

        addRenderableWidget(Button.builder(aimMode.displayName(), b -> {
            aimMode = aimMode.next();
            b.setMessage(aimMode.displayName());
        }).bounds(x + 12, y + 84, 232, 18).build());

        manualXBox = createBox(x + 30, y + 108, 56, be != null ? be.getManualX() : 0);
        manualYBox = createBox(x + 112, y + 108, 52, be != null ? be.getManualY() : 64);
        manualZBox = createBox(x + 188, y + 108, 56, be != null ? be.getManualZ() : 0);

        toleranceBox = createBox(x + 84, y + 130, 38, be != null ? be.getToleranceDeg() : 3);
        gainBox = createBox(x + 206, y + 130, 38, be != null ? be.getTorqueGain() : 6);

        addRenderableWidget(Button.builder(
                Component.translatable("gui.createnavigated.gimbal.ballistic_lead", ballisticLead ? "ON" : "OFF"),
                b -> {
                    ballisticLead = !ballisticLead;
                    b.setMessage(Component.translatable("gui.createnavigated.gimbal.ballistic_lead", ballisticLead ? "ON" : "OFF"));
                }).bounds(x + 12, y + 152, 114, 18).build());

        addRenderableWidget(Button.builder(
                Component.translatable("gui.createnavigated.gimbal.apply_torque", applyTorque ? "ON" : "OFF"),
                b -> {
                    applyTorque = !applyTorque;
                    b.setMessage(Component.translatable("gui.createnavigated.gimbal.apply_torque", applyTorque ? "ON" : "OFF"));
                }).bounds(x + 130, y + 152, 114, 18).build());

        addRenderableWidget(Button.builder(Component.translatable("gui.createnavigated.gimbal.save"), b -> saveAndClose())
                .bounds(x + 12, y + PANEL_HEIGHT - 26, 114, 18).build());

        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose())
                .bounds(x + 130, y + PANEL_HEIGHT - 26, 114, 18).build());
    }

    private EditBox createBox(int x, int y, int width, int value) {
        EditBox box = new EditBox(font, x, y, width, 15, Component.literal("Val"));
        box.setMaxLength(8);
        box.setValue(String.valueOf(value));
        addRenderableWidget(box);
        return box;
    }

    private void saveAndClose() {
        PacketDistributor.sendToServer(new SaveGimbalConfigPayload(
                menu.blockPos,
                aimMode.key(),
                parseIntOr(manualXBox.getValue(), 0),
                parseIntOr(manualYBox.getValue(), 64),
                parseIntOr(manualZBox.getValue(), 0),
                parseIntOr(toleranceBox.getValue(), 3),
                parseIntOr(gainBox.getValue(), 6),
                ballisticLead,
                applyTorque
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
    protected void renderBg(@NotNull GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;

        g.fill(x, y, x + PANEL_WIDTH, y + PANEL_HEIGHT, BG_DARK_BLUE);
        g.renderOutline(x, y, PANEL_WIDTH, PANEL_HEIGHT, PANEL_BORDER);
        g.renderOutline(x + 1, y + 1, PANEL_WIDTH - 2, PANEL_HEIGHT - 2, GOLD_ACCENT);

        // Live telemetry card
        g.fill(x + 10, y + 32, x + PANEL_WIDTH - 10, y + 78, SLOT_BG);
        g.renderOutline(x + 10, y + 32, PANEL_WIDTH - 20, 46, SLOT_BORDER);
    }

    @Override
    protected void renderLabels(@NotNull GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, 10, 8, GOLD_TEXT, false);

        GimbalBlockEntity be = menu.blockEntity;
        BlockPos linked = be != null ? be.getLinkedControllerPos() : null;
        String linkedText = linked != null
                ? "Ctrl: (" + linked.getX() + ", " + linked.getY() + ", " + linked.getZ() + ")"
                : "Ctrl: Unlinked";
        g.drawString(font, font.plainSubstrByWidth(linkedText, 236), 10, 20, MUTED_TEXT, false);

        if (be != null && be.hasTarget() && be.getTargetWorldPos() != null) {
            Vec3 tp = be.getTargetWorldPos();
            String status = be.isAligned() ? "ALIGNED" : String.format("ERR %.1f°", be.getAngleErrorDeg());
            int statusColor = be.isAligned() ? COL_GREEN : GOLD_TEXT;
            g.drawString(font, font.plainSubstrByWidth(be.getTargetLabel(), 154), 15, 37, TEXT_LIGHT, false);
            g.drawString(font, status, PANEL_WIDTH - 15 - font.width(status), 37, statusColor, false);

            String posLine = String.format("Tgt: (%.0f, %.0f, %.0f)  %.1fm", tp.x, tp.y, tp.z, be.getDistance());
            g.drawString(font, font.plainSubstrByWidth(posLine, 226), 15, 50, MUTED_TEXT, false);

            String angLine = String.format("Yaw: %.0f°/%.0f°  Pitch: %.0f°/%.0f°  RS:%d",
                    be.getCurrentYaw(), be.getDesiredYaw(),
                    be.getCurrentPitch(), be.getDesiredPitch(),
                    be.getAlignmentSignal());
            g.drawString(font, font.plainSubstrByWidth(angLine, 226), 15, 63, MUTED_TEXT, false);
        } else {
            g.drawString(font, "Target: None", 15, 44, MUTED_TEXT, false);
            g.drawString(font, "Link a Nav Controller or pick Manual mode", 15, 58, MUTED_TEXT, false);
        }

        g.drawString(font, "X:", 16, 112, GOLD_TEXT, false);
        g.drawString(font, "Y:", 98, 112, GOLD_TEXT, false);
        g.drawString(font, "Z:", 174, 112, GOLD_TEXT, false);
        g.drawString(font, "Tol (°):", 16, 134, GOLD_TEXT, false);
        g.drawString(font, "Torque:", 134, 134, GOLD_TEXT, false);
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
    public void render(@NotNull GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g, mouseX, mouseY, partialTick);
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
    }
}
