package com.panda.createnavigated.menu;

import com.panda.createnavigated.blockentity.OnboardNavControllerBlockEntity;
import com.panda.createnavigated.network.SaveRoutePlanPayload;
import com.panda.createnavigated.route.ControlMode;
import com.panda.createnavigated.route.RouteConfig;
import com.panda.createnavigated.route.RouteInstruction;
import com.panda.createnavigated.route.RouteInstruction.InstructionType;
import com.panda.createnavigated.route.RouteMode;
import com.panda.createnavigated.route.RoutePlanData;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/**
 * Two-tab Route Plan editor matching NavControllerScreen's slate-blue/gold palette:
 * - Instructions tab: type selector, dynamic parameter EditBoxes, '+' button, scrollable list (^ / v / x).
 * - Config tab: 2D/3D toggle, 6 max redstone levels (0-15), dock coords, cruising Y & ballistic
 *   toggle (active in 3D), and road blocks list.
 */
public class RoutePlanScreen extends AbstractContainerScreen<RoutePlanMenu> {
    private static final int BG_DARK_BLUE = 0xFF283747;
    private static final int PANEL_BORDER = 0xFF141D26;
    private static final int SLOT_BG = 0xFF1E2B38;
    private static final int SLOT_BORDER = 0xFF476078;
    private static final int GOLD_TEXT = 0xFFE6C27A;
    private static final int GOLD_ACCENT = 0xFFD4A857;
    private static final int MUTED_TEXT = 0xFF9AA8B8;

    private static final int PANEL_WIDTH = 308;
    private static final int PANEL_HEIGHT = 236;
    private static final int VISIBLE_INSTRUCTIONS = 5;
    private static final int VISIBLE_ROAD_BLOCKS = 2;

    private enum Tab {
        INSTRUCTIONS,
        CONFIG
    }

    private Tab activeTab = Tab.INSTRUCTIONS;

    // Editable RouteConfig state
    private RouteMode mode;
    private ControlMode controlMode;
    private final String[] redstoneLevelTexts = new String[RouteConfig.CHANNEL_COUNT];
    private final List<ResourceLocation> roadBlocks = new ArrayList<>();
    private String cruisingAltText;
    private String arrivalRadiusText;
    private boolean ballisticTrajectory;
    private boolean hasDock;
    private String dockXText;
    private String dockYText;
    private String dockZText;
    private String roadBlockInputText = "";
    private int roadScroll = 0;

    // Editable instructions state
    private final List<RouteInstruction> instructions = new ArrayList<>();
    private int instScroll = 0;

    // Draft instruction inputs
    private InstructionType draftType = InstructionType.GO_TO_WAYPOINT;
    private String draftLabel = "";
    private String draftX = "0";
    private String draftY = "64";
    private String draftZ = "0";
    private String draftValue = "1";
    private String draftExtra = "20";

    // Active widgets
    private EditBox labelBox;
    private EditBox xBox;
    private EditBox yBox;
    private EditBox zBox;
    private EditBox valueBox;
    private EditBox extraBox;

    private final EditBox[] redstoneBoxes = new EditBox[RouteConfig.CHANNEL_COUNT];
    private EditBox dockXBox;
    private EditBox dockYBox;
    private EditBox dockZBox;
    private EditBox cruisingAltBox;
    private EditBox arrivalRadiusBox;
    private EditBox roadBlockBox;

    public RoutePlanScreen(RoutePlanMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = PANEL_WIDTH;
        this.imageHeight = PANEL_HEIGHT;

        RoutePlanData initial = menu.getInitialData();
        RouteConfig cfg = initial.config();
        this.mode = cfg.mode();
        this.controlMode = cfg.controlMode();
        for (int i = 0; i < RouteConfig.CHANNEL_COUNT; i++) {
            this.redstoneLevelTexts[i] = String.valueOf(cfg.getMaxRedstoneLevel(i));
        }
        this.roadBlocks.addAll(cfg.roadBlocks());
        this.cruisingAltText = String.valueOf(cfg.cruisingAltitude());
        this.arrivalRadiusText = String.valueOf(cfg.arrivalRadius());
        this.ballisticTrajectory = cfg.ballisticTrajectory();
        this.hasDock = cfg.hasDock();
        this.dockXText = String.valueOf(cfg.dockPos().getX());
        this.dockYText = String.valueOf(cfg.dockPos().getY());
        this.dockZText = String.valueOf(cfg.dockPos().getZ());

        this.instructions.addAll(initial.instructions());
    }

    @Override
    protected void init() {
        super.init();
        rebuildTabWidgets();
    }

    private void switchTab(Tab target) {
        if (activeTab == target) return;
        snapshotInputs();
        activeTab = target;
        rebuildWidgets();
    }

    private void rebuildTabWidgets() {
        labelBox = null;
        xBox = null;
        yBox = null;
        zBox = null;
        valueBox = null;
        extraBox = null;
        dockXBox = null;
        dockYBox = null;
        dockZBox = null;
        cruisingAltBox = null;
        arrivalRadiusBox = null;
        roadBlockBox = null;
        for (int i = 0; i < RouteConfig.CHANNEL_COUNT; i++) {
            redstoneBoxes[i] = null;
        }

        int x = this.leftPos;
        int y = this.topPos;

        // Top tabs styled like NavControllerScreen
        Button instTabBtn = Button.builder(
                        Component.translatable("gui.createnavigated.route_plan.tab.instructions"),
                        b -> switchTab(Tab.INSTRUCTIONS))
                .bounds(x + 6, y - 18, 92, 16)
                .build();
        instTabBtn.active = activeTab != Tab.INSTRUCTIONS;
        addRenderableWidget(instTabBtn);

        Button cfgTabBtn = Button.builder(
                        Component.translatable("gui.createnavigated.route_plan.tab.config"),
                        b -> switchTab(Tab.CONFIG))
                .bounds(x + 102, y - 18, 72, 16)
                .build();
        cfgTabBtn.active = activeTab != Tab.CONFIG;
        addRenderableWidget(cfgTabBtn);

        if (activeTab == Tab.INSTRUCTIONS) {
            initInstructionsTab(x, y);
        } else {
            initConfigTab(x, y);
        }

        addRenderableWidget(Button.builder(
                        Component.translatable("gui.createnavigated.route_plan.save"),
                        b -> saveAndClose())
                .bounds(x + 10, y + PANEL_HEIGHT - 24, 140, 18)
                .build());

        addRenderableWidget(Button.builder(
                        Component.translatable("gui.cancel"),
                        b -> onClose())
                .bounds(x + 158, y + PANEL_HEIGHT - 24, 140, 18)
                .build());
    }

    private void initInstructionsTab(int x, int y) {
        // Type selector + '+' append button
        addRenderableWidget(Button.builder(draftType.displayName(), b -> {
            snapshotInputs();
            draftType = draftType.next();
            applyDraftDefaults(draftType);
            rebuildWidgets();
        }).bounds(x + 10, y + 22, 260, 18).build());

        addRenderableWidget(Button.builder(Component.literal("+"), b -> addInstruction())
                .bounds(x + 274, y + 22, 24, 18)
                .build());

        // Dynamic parameter EditBoxes for selected type
        switch (draftType) {
            case GO_TO_WAYPOINT -> {
                labelBox = createBox(x + 10, y + 46, 128, 16, 64, draftLabel, "Label");
                xBox = createBox(x + 144, y + 46, 48, 16, 8, draftX, "X");
                yBox = createBox(x + 196, y + 46, 46, 16, 8, draftY, "Y");
                zBox = createBox(x + 246, y + 46, 52, 16, 8, draftZ, "Z");
            }
            case WAIT_REDSTONE -> valueBox = createBox(x + 114, y + 46, 54, 16, 2, draftValue, "1-15");
            case LOOP -> valueBox = createBox(x + 114, y + 46, 64, 16, 4, draftValue, "0=inf");
            case WAIT_TIME -> valueBox = createBox(x + 114, y + 46, 64, 16, 6, draftValue, "sec");
            case PULSE_REDSTONE_LINK -> {
                valueBox = createBox(x + 74, y + 46, 52, 16, 2, draftValue, "1-15");
                extraBox = createBox(x + 192, y + 46, 64, 16, 4, draftExtra, "ticks");
            }
            case FOLLOW_RADAR -> {
                valueBox = createBox(x + 74, y + 46, 52, 16, 2, draftValue, "0-64");
                extraBox = createBox(x + 198, y + 46, 64, 16, 4, draftExtra, "0=inf");
            }
            default -> {
                // MAP_ROAD, RETURN_TO_DOCK, WAIT_BATTERY_FULL, UNDOCK take no inline params
            }
        }

        // Scrollable instruction list rows with ^ / v / x controls
        clampInstScroll();
        int rowY = y + 76;
        for (int i = 0; i < VISIBLE_INSTRUCTIONS; i++) {
            int idx = instScroll + i;
            if (idx >= instructions.size()) break;

            if (idx > 0) {
                addRenderableWidget(Button.builder(Component.literal("^"), b -> {
                    snapshotInputs();
                    RouteInstruction item = instructions.remove(idx);
                    instructions.add(idx - 1, item);
                    rebuildWidgets();
                }).bounds(x + 236, rowY, 18, 16).build());
            }
            if (idx < instructions.size() - 1) {
                addRenderableWidget(Button.builder(Component.literal("v"), b -> {
                    snapshotInputs();
                    RouteInstruction item = instructions.remove(idx);
                    instructions.add(idx + 1, item);
                    rebuildWidgets();
                }).bounds(x + 256, rowY, 18, 16).build());
            }
            addRenderableWidget(Button.builder(Component.literal("x"), b -> {
                snapshotInputs();
                instructions.remove(idx);
                clampInstScroll();
                rebuildWidgets();
            }).bounds(x + 276, rowY, 18, 16).build());

            rowY += 22;
        }

        if (instructions.size() > VISIBLE_INSTRUCTIONS) {
            addRenderableWidget(Button.builder(Component.literal("Pg^"), b -> {
                instScroll = Math.max(0, instScroll - 1);
                rebuildWidgets();
            }).bounds(x + 236, y + 188, 28, 16).build());

            addRenderableWidget(Button.builder(Component.literal("Pgv"), b -> {
                instScroll = Math.min(Math.max(0, instructions.size() - VISIBLE_INSTRUCTIONS), instScroll + 1);
                rebuildWidgets();
            }).bounds(x + 266, y + 188, 28, 16).build());
        }
    }

    private void initConfigTab(int x, int y) {
        // 2D / 3D toggle
        addRenderableWidget(Button.builder(mode.displayName(), b -> {
            snapshotInputs();
            mode = (mode == RouteMode.MODE_2D) ? RouteMode.MODE_3D : RouteMode.MODE_2D;
            rebuildWidgets();
        }).bounds(x + 10, y + 22, 140, 18).build());

        // Ballistic toggle (3D only)
        Button ballisticBtn = Button.builder(
                Component.translatable("gui.createnavigated.route_plan.ballistic", ballisticTrajectory ? "ON" : "OFF"),
                b -> {
                    snapshotInputs();
                    ballisticTrajectory = !ballisticTrajectory;
                    b.setMessage(Component.translatable("gui.createnavigated.route_plan.ballistic", ballisticTrajectory ? "ON" : "OFF"));
                }).bounds(x + 158, y + 22, 140, 18).build();
        ballisticBtn.active = (mode == RouteMode.MODE_3D);
        addRenderableWidget(ballisticBtn);

        // Control mode toggle (Standard 6-ch vs Plane 4-ch) + Cruising Y (3D only)
        addRenderableWidget(Button.builder(controlMode.displayName(), b -> {
            snapshotInputs();
            controlMode = controlMode.toggle();
            rebuildWidgets();
        }).bounds(x + 10, y + 45, 140, 17).build());

        cruisingAltBox = createBox(x + 196, y + 46, 34, 15, 4, cruisingAltText, "Y");
        cruisingAltBox.setEditable(mode == RouteMode.MODE_3D);
        arrivalRadiusBox = createBox(x + 260, y + 46, 38, 15, 2, arrivalRadiusText, "1-32");

        // Dock X/Y/Z + Set/Clear toggle
        dockXBox = createBox(x + 48, y + 68, 46, 15, 8, dockXText, "X");
        dockYBox = createBox(x + 98, y + 68, 42, 15, 8, dockYText, "Y");
        dockZBox = createBox(x + 144, y + 68, 46, 15, 8, dockZText, "Z");
        addRenderableWidget(Button.builder(
                Component.translatable(hasDock ? "gui.createnavigated.route_plan.dock.clear" : "gui.createnavigated.route_plan.dock.set"),
                b -> {
                    snapshotInputs();
                    hasDock = !hasDock;
                    rebuildWidgets();
                }).bounds(x + 196, y + 67, 102, 17).build());

        // 6 compact Max Redstone Level inputs (0-15) matching CHANNEL_LABELS
        int leftColX = x + 76;
        int rightColX = x + 224;
        for (int i = 0; i < RouteConfig.CHANNEL_COUNT; i++) {
            int col = i / 3;
            int row = i % 3;
            int bx = col == 0 ? leftColX : rightColX;
            int by = y + 98 + row * 19;
            redstoneBoxes[i] = createBox(bx, by, 44, 15, 2, redstoneLevelTexts[i], "0-15");
        }

        // Road Blocks input + add button
        roadBlockBox = createBox(x + 10, y + 162, 232, 15, 128, roadBlockInputText, "minecraft:stone_bricks");
        addRenderableWidget(Button.builder(Component.literal("+ Add"), b -> addRoadBlock())
                .bounds(x + 246, y + 161, 52, 17)
                .build());

        clampRoadScroll();
        int ry = y + 181;
        for (int i = 0; i < VISIBLE_ROAD_BLOCKS; i++) {
            int idx = roadScroll + i;
            if (idx >= roadBlocks.size()) break;
            addRenderableWidget(Button.builder(Component.literal("x"), b -> {
                snapshotInputs();
                roadBlocks.remove(idx);
                clampRoadScroll();
                rebuildWidgets();
            }).bounds(x + 260, ry, 16, 13).build());
            ry += 14;
        }
        if (roadBlocks.size() > VISIBLE_ROAD_BLOCKS) {
            addRenderableWidget(Button.builder(Component.literal("^"), b -> {
                roadScroll = Math.max(0, roadScroll - 1);
                rebuildWidgets();
            }).bounds(x + 280, y + 181, 16, 13).build());
            addRenderableWidget(Button.builder(Component.literal("v"), b -> {
                roadScroll = Math.min(Math.max(0, roadBlocks.size() - VISIBLE_ROAD_BLOCKS), roadScroll + 1);
                rebuildWidgets();
            }).bounds(x + 280, y + 195, 16, 13).build());
        }
    }

    private EditBox createBox(int x, int y, int width, int height, int maxLen, String value, String hint) {
        EditBox box = new EditBox(this.font, x, y, width, height, Component.literal(hint));
        box.setMaxLength(maxLen);
        box.setValue(value);
        box.setHint(Component.literal(hint));
        addRenderableWidget(box);
        return box;
    }

    private void applyDraftDefaults(InstructionType type) {
        switch (type) {
            case WAIT_REDSTONE -> draftValue = "1";
            case LOOP -> draftValue = "0";
            case WAIT_TIME -> draftValue = "5";
            case PULSE_REDSTONE_LINK -> {
                draftValue = "15";
                draftExtra = "20";
            }
            case FOLLOW_RADAR -> {
                draftValue = "6";
                draftExtra = "0";
            }
            default -> {}
        }
    }

    private void addInstruction() {
        if (instructions.size() >= RoutePlanData.MAX_INSTRUCTIONS) return;
        snapshotInputs();
        RouteInstruction added = new RouteInstruction(
                draftType,
                draftLabel,
                parseIntOr(draftX, 0),
                parseIntOr(draftY, 64),
                parseIntOr(draftZ, 0),
                parseIntOr(draftValue, 1),
                parseIntOr(draftExtra, 20)
        );
        instructions.add(added);
        instScroll = Math.max(0, instructions.size() - VISIBLE_INSTRUCTIONS);
        rebuildWidgets();
    }

    private void addRoadBlock() {
        if (roadBlocks.size() >= RouteConfig.MAX_ROAD_BLOCKS) return;
        snapshotInputs();
        ResourceLocation parsed = ResourceLocation.tryParse(roadBlockInputText.trim());
        if (parsed != null && !roadBlocks.contains(parsed)) {
            roadBlocks.add(parsed);
            roadBlockInputText = "";
            roadScroll = Math.max(0, roadBlocks.size() - VISIBLE_ROAD_BLOCKS);
            rebuildWidgets();
        }
    }

    private void snapshotInputs() {
        if (labelBox != null) draftLabel = labelBox.getValue().trim();
        if (xBox != null) draftX = xBox.getValue().trim();
        if (yBox != null) draftY = yBox.getValue().trim();
        if (zBox != null) draftZ = zBox.getValue().trim();
        if (valueBox != null) draftValue = valueBox.getValue().trim();
        if (extraBox != null) draftExtra = extraBox.getValue().trim();

        for (int i = 0; i < RouteConfig.CHANNEL_COUNT; i++) {
            if (redstoneBoxes[i] != null) {
                redstoneLevelTexts[i] = redstoneBoxes[i].getValue().trim();
            }
        }
        if (dockXBox != null) dockXText = dockXBox.getValue().trim();
        if (dockYBox != null) dockYText = dockYBox.getValue().trim();
        if (dockZBox != null) dockZText = dockZBox.getValue().trim();
        if (cruisingAltBox != null) cruisingAltText = cruisingAltBox.getValue().trim();
        if (arrivalRadiusBox != null) arrivalRadiusText = arrivalRadiusBox.getValue().trim();
        if (roadBlockBox != null) roadBlockInputText = roadBlockBox.getValue().trim();
    }

    private void saveAndClose() {
        snapshotInputs();
        List<Integer> maxLevels = new ArrayList<>(RouteConfig.CHANNEL_COUNT);
        for (int i = 0; i < RouteConfig.CHANNEL_COUNT; i++) {
            maxLevels.add(RouteConfig.clampLevel(parseIntOr(redstoneLevelTexts[i], 15)));
        }

        BlockPos dock = new BlockPos(
                parseIntOr(dockXText, 0),
                parseIntOr(dockYText, 64),
                parseIntOr(dockZText, 0)
        );

        RouteConfig config = new RouteConfig(
                mode,
                controlMode,
                maxLevels,
                List.copyOf(roadBlocks),
                parseIntOr(cruisingAltText, 100),
                ballisticTrajectory,
                hasDock,
                dock,
                RouteConfig.clampArrivalRadius(parseIntOr(arrivalRadiusText, RouteConfig.DEFAULT_ARRIVAL_RADIUS))
        );

        RoutePlanData data = new RoutePlanData(config, List.copyOf(instructions));
        PacketDistributor.sendToServer(new SaveRoutePlanPayload(this.menu.getHand(), data));
        onClose();
    }

    private void clampInstScroll() {
        instScroll = Math.max(0, Math.min(instScroll, Math.max(0, instructions.size() - VISIBLE_INSTRUCTIONS)));
    }

    private void clampRoadScroll() {
        roadScroll = Math.max(0, Math.min(roadScroll, Math.max(0, roadBlocks.size() - VISIBLE_ROAD_BLOCKS)));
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

        guiGraphics.fill(x, y, x + this.imageWidth, y + this.imageHeight, BG_DARK_BLUE);
        guiGraphics.renderOutline(x, y, this.imageWidth, this.imageHeight, PANEL_BORDER);
        guiGraphics.renderOutline(x + 1, y + 1, this.imageWidth - 2, this.imageHeight - 2, GOLD_ACCENT);

        if (activeTab == Tab.INSTRUCTIONS) {
            guiGraphics.fill(x + 8, y + 72, x + PANEL_WIDTH - 8, y + 186, SLOT_BG);
            guiGraphics.renderOutline(x + 8, y + 72, PANEL_WIDTH - 16, 114, SLOT_BORDER);
        } else {
            guiGraphics.fill(x + 8, y + 180, x + PANEL_WIDTH - 8, y + 210, SLOT_BG);
            guiGraphics.renderOutline(x + 8, y + 180, PANEL_WIDTH - 16, 30, SLOT_BORDER);
        }
    }

    @Override
    protected void renderLabels(@NotNull GuiGraphics guiGraphics, int mouseX, int mouseY) {
        guiGraphics.drawString(this.font, this.title, 10, 8, GOLD_TEXT, false);

        if (activeTab == Tab.INSTRUCTIONS) {
            switch (draftType) {
                case WAIT_REDSTONE -> guiGraphics.drawString(this.font, Component.translatable("gui.createnavigated.route_plan.param.min_signal"), 10, 50, GOLD_TEXT, false);
                case LOOP -> guiGraphics.drawString(this.font, Component.translatable("gui.createnavigated.route_plan.param.repeat"), 10, 50, GOLD_TEXT, false);
                case WAIT_TIME -> guiGraphics.drawString(this.font, Component.translatable("gui.createnavigated.route_plan.param.seconds"), 10, 50, GOLD_TEXT, false);
                case PULSE_REDSTONE_LINK -> {
                    guiGraphics.drawString(this.font, Component.translatable("gui.createnavigated.route_plan.param.str"), 10, 50, GOLD_TEXT, false);
                    guiGraphics.drawString(this.font, Component.translatable("gui.createnavigated.route_plan.param.ticks"), 136, 50, GOLD_TEXT, false);
                }
                case FOLLOW_RADAR -> {
                    guiGraphics.drawString(this.font, Component.translatable("gui.createnavigated.route_plan.param.dist"), 10, 50, GOLD_TEXT, false);
                    guiGraphics.drawString(this.font, Component.translatable("gui.createnavigated.route_plan.param.timeout"), 136, 50, GOLD_TEXT, false);
                }
                case MAP_ROAD -> guiGraphics.drawString(this.font, Component.translatable("gui.createnavigated.route_plan.inst.map_road.hint"), 10, 50, MUTED_TEXT, false);
                case RETURN_TO_DOCK -> guiGraphics.drawString(this.font, Component.translatable("gui.createnavigated.route_plan.inst.return_to_dock.hint"), 10, 50, MUTED_TEXT, false);
                default -> {}
            }

            if (instructions.isEmpty()) {
                guiGraphics.drawString(this.font, Component.translatable("gui.createnavigated.route_plan.empty"), 16, 124, MUTED_TEXT, false);
            } else {
                int rowY = 80;
                for (int i = 0; i < VISIBLE_INSTRUCTIONS; i++) {
                    int idx = instScroll + i;
                    if (idx >= instructions.size()) break;
                    RouteInstruction inst = instructions.get(idx);
                    String line = (idx + 1) + ". " + inst.summary();
                    guiGraphics.drawString(this.font, this.font.plainSubstrByWidth(line, 218), 14, rowY, GOLD_TEXT, false);
                    rowY += 22;
                }
            }

            guiGraphics.drawString(this.font,
                    Component.translatable("gui.createnavigated.route_plan.steps_count", instructions.size(), RoutePlanData.MAX_INSTRUCTIONS),
                    10, 192, MUTED_TEXT, false);
        } else {
            int altColor = (mode == RouteMode.MODE_3D) ? GOLD_TEXT : MUTED_TEXT;
            guiGraphics.drawString(this.font, Component.translatable("gui.createnavigated.route_plan.cruise_y"), 156, 50, altColor, false);
            guiGraphics.drawString(this.font, "Rad:", 236, 50, GOLD_TEXT, false);
            guiGraphics.drawString(this.font, Component.translatable("gui.createnavigated.route_plan.dock"), 10, 72, GOLD_TEXT, false);

            guiGraphics.drawString(this.font, Component.translatable("gui.createnavigated.route_plan.max_redstone"), 10, 86, GOLD_TEXT, false);
            for (int i = 0; i < RouteConfig.CHANNEL_COUNT; i++) {
                int col = i / 3;
                int row = i % 3;
                int lx = col == 0 ? 10 : 158;
                int ly = 102 + row * 19;
                String[] labels = (controlMode == ControlMode.PLANE) ? OnboardNavControllerBlockEntity.PLANE_CHANNEL_LABELS : OnboardNavControllerBlockEntity.CHANNEL_LABELS;
                guiGraphics.drawString(this.font, labels[i], lx, ly, MUTED_TEXT, false);
            }

            guiGraphics.drawString(this.font,
                    Component.translatable("gui.createnavigated.route_plan.road_blocks", roadBlocks.size(), RouteConfig.MAX_ROAD_BLOCKS),
                    10, 152, GOLD_TEXT, false);

            if (roadBlocks.isEmpty()) {
                guiGraphics.drawString(this.font, Component.translatable("gui.createnavigated.route_plan.road_blocks.empty"), 14, 190, MUTED_TEXT, false);
            } else {
                int ry = 184;
                for (int i = 0; i < VISIBLE_ROAD_BLOCKS; i++) {
                    int idx = roadScroll + i;
                    if (idx >= roadBlocks.size()) break;
                    String text = this.font.plainSubstrByWidth(roadBlocks.get(idx).toString(), 240);
                    guiGraphics.drawString(this.font, text, 14, ry, GOLD_TEXT, false);
                    ry += 14;
                }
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

        if (activeTab == Tab.INSTRUCTIONS) {
            int rowY = this.topPos + 76;
            for (int i = 0; i < VISIBLE_INSTRUCTIONS; i++) {
                int idx = instScroll + i;
                if (idx >= instructions.size()) break;
                RouteInstruction inst = instructions.get(idx);
                if (mouseX >= this.leftPos + 12 && mouseX < this.leftPos + 232 && mouseY >= rowY && mouseY < rowY + 18) {
                    if (inst.type() == InstructionType.MAP_ROAD || inst.type() == InstructionType.FOLLOW_RADAR) {
                        guiGraphics.renderTooltip(this.font, inst.detailTooltip(), mouseX, mouseY);
                        return;
                    }
                }
                rowY += 22;
            }
        }

        this.renderTooltip(guiGraphics, mouseX, mouseY);
    }
}
