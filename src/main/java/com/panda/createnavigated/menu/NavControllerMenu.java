package com.panda.createnavigated.menu;

import com.panda.createnavigated.ModItems;
import com.panda.createnavigated.blockentity.OnboardNavControllerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

public class NavControllerMenu extends AbstractContainerMenu {
    public enum Tab {
        CARDS,
        LINKS
    }

    public static final int GHOST_GRID_X = 112;
    public static final int GHOST_GRID_Y = 24;
    public static final int GHOST_COL_STEP = 22;
    public static final int GHOST_ROW_STEP = 19;
    public static final int PLAYER_INV_Y = 154;
    public static final int HOTBAR_Y = 212;

    public final OnboardNavControllerBlockEntity blockEntity;
    private final ToggleableSlot diskSlot;
    private final ToggleableSlot planSlot;
    private final List<GhostLinkSlot> ghostSlots = new ArrayList<>();
    private Tab activeTab = Tab.CARDS;

    public NavControllerMenu(MenuType<?> type, int id, Inventory inv, FriendlyByteBuf extraData) {
        this(type, id, inv, resolveBlockEntity(inv, extraData.readBlockPos()));
    }

    public NavControllerMenu(MenuType<?> type, int id, Inventory inv, OnboardNavControllerBlockEntity be) {
        super(type, id);
        this.blockEntity = be;

        // Real slots: 0 = storage disk, 1 = route plan
        this.diskSlot = (ToggleableSlot) addSlot(new ToggleableSlot(be.inventory, 0, 26, 35) {
            @Override
            public boolean mayPlace(@NotNull ItemStack stack) {
                return be.isValidDisk(stack);
            }
        });
        this.planSlot = (ToggleableSlot) addSlot(new ToggleableSlot(be.inventory, 1, 62, 35) {
            @Override
            public boolean mayPlace(@NotNull ItemStack stack) {
                return stack.is(ModItems.ROUTE_PLAN.get());
            }
        });

        // Player inventory (3x9 + hotbar), visible on both tabs
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inv, col + row * 9 + 9, 8 + col * 18, PLAYER_INV_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inv, col, 8 + col * 18, HOTBAR_Y));
        }

        // 2x6 ghost Redstone Link frequency slots (indices 38..49)
        for (int i = 0; i < OnboardNavControllerBlockEntity.GHOST_LINK_COUNT; i++) {
            int row = i / 2;
            int col = i % 2;
            int gx = GHOST_GRID_X + col * GHOST_COL_STEP;
            int gy = GHOST_GRID_Y + row * GHOST_ROW_STEP;
            GhostLinkSlot slot = new GhostLinkSlot(be, i, gx, gy);
            ghostSlots.add(slot);
            addSlot(slot);
        }

        applyTabVisibility();
    }

    private static OnboardNavControllerBlockEntity resolveBlockEntity(Inventory inv, BlockPos pos) {
        BlockEntity be = inv.player.level().getBlockEntity(pos);
        return be instanceof OnboardNavControllerBlockEntity controller ? controller : null;
    }

    public Tab getActiveTab() {
        return activeTab;
    }

    public void setActiveTab(Tab tab) {
        if (this.activeTab == tab) return;
        this.activeTab = tab;
        applyTabVisibility();
    }

    public List<GhostLinkSlot> getGhostSlots() {
        return ghostSlots;
    }

    private void applyTabVisibility() {
        boolean onCards = (this.activeTab == Tab.CARDS);
        if (this.diskSlot != null) this.diskSlot.setVisible(onCards);
        if (this.planSlot != null) this.planSlot.setVisible(onCards);
        for (GhostLinkSlot ghost : this.ghostSlots) {
            ghost.setVisible(!onCards);
        }
    }

    @Override
    public boolean canDragTo(@NotNull Slot slot) {
        return !(slot instanceof GhostLinkSlot) && super.canDragTo(slot);
    }

    @Override
    public boolean canTakeItemForPickAll(@NotNull ItemStack stack, @NotNull Slot slot) {
        return !(slot instanceof GhostLinkSlot) && super.canTakeItemForPickAll(stack, slot);
    }

    @Override
    public void clicked(int slotId, int button, @NotNull ClickType clickType, @NotNull Player player) {
        if (slotId >= 0 && slotId < this.slots.size() && this.slots.get(slotId) instanceof GhostLinkSlot ghostSlot) {
            if (!ghostSlot.isActive() || clickType == ClickType.THROW) {
                return;
            }
            if (button == 1 || button == 2 || clickType == ClickType.CLONE || getCarried().isEmpty()) {
                blockEntity.setGhostLink(ghostSlot.ghostIndex, ItemStack.EMPTY);
            } else {
                blockEntity.setGhostLink(ghostSlot.ghostIndex, getCarried().copyWithCount(1));
            }
            ghostSlot.setChanged();
            return;
        }
        super.clicked(slotId, button, clickType, player);
    }

    @Override
    public @NotNull ItemStack quickMoveStack(@NotNull Player player, int index) {
        if (index < 0 || index >= 38) return ItemStack.EMPTY;

        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;

        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();

        if (index < 2) {
            if (!moveItemStackTo(stack, 2, 38, true)) return ItemStack.EMPTY;
        } else {
            if (!moveItemStackTo(stack, 0, 2, false)) return ItemStack.EMPTY;
        }

        if (stack.isEmpty()) slot.set(ItemStack.EMPTY);
        else slot.setChanged();

        return copy;
    }

    @Override
    public boolean stillValid(@NotNull Player player) {
        return blockEntity != null && !blockEntity.isRemoved()
                && player.distanceToSqr(blockEntity.getBlockPos().getCenter()) <= 64.0;
    }

    public static class ToggleableSlot extends SlotItemHandler {
        private boolean visible = true;

        public ToggleableSlot(IItemHandler itemHandler, int index, int xPosition, int yPosition) {
            super(itemHandler, index, xPosition, yPosition);
        }

        public void setVisible(boolean visible) {
            this.visible = visible;
        }

        @Override
        public boolean isActive() {
            return this.visible;
        }
    }

    public static class GhostLinkSlot extends Slot {
        public final int ghostIndex;
        private final OnboardNavControllerBlockEntity be;
        private boolean visible = false;

        public GhostLinkSlot(OnboardNavControllerBlockEntity be, int ghostIndex, int x, int y) {
            super(new SimpleContainer(1), 0, x, y);
            this.be = be;
            this.ghostIndex = ghostIndex;
        }

        public void setVisible(boolean visible) {
            this.visible = visible;
        }

        @Override
        public boolean isActive() {
            return this.visible;
        }

        @Override
        public @NotNull ItemStack getItem() {
            return be != null ? be.ghostLinks.get(ghostIndex) : ItemStack.EMPTY;
        }

        @Override
        public void set(@NotNull ItemStack stack) {
            if (be != null) {
                be.setGhostLink(ghostIndex, stack);
            }
            setChanged();
        }

        @Override
        public boolean mayPlace(@NotNull ItemStack stack) {
            return false;
        }

        @Override
        public boolean mayPickup(@NotNull Player player) {
            return false;
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }
    }

    @Override
    public boolean clickMenuButton(@NotNull Player player, int id) {
        if (id == Tab.CARDS.ordinal()) {
            setActiveTab(Tab.CARDS);
            return true;
        }
        if (id == Tab.LINKS.ordinal()) {
            setActiveTab(Tab.LINKS);
            return true;
        }
        return false;
    }

}
