package com.panda.createnavigated.menu;

import com.panda.createnavigated.ModItems;
import com.panda.createnavigated.blockentity.OnboardNavControllerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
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

public class NavControllerMenu extends AbstractContainerMenu {
    public enum Tab {
        CARDS,
        LINKS
    }

    public final OnboardNavControllerBlockEntity blockEntity;
    private final int ghostStartIndex;
    private final ToggleableSlot diskSlot;
    private final ToggleableSlot planSlot;
    private Tab activeTab = Tab.CARDS;

    public NavControllerMenu(MenuType<?> type, int id, Inventory inv, FriendlyByteBuf extraData) {
        this(type, id, inv, resolveBlockEntity(inv, extraData.readBlockPos()), true);
    }

    public NavControllerMenu(MenuType<?> type, int id, Inventory inv, OnboardNavControllerBlockEntity be) {
        this(type, id, inv, be, false);
    }

    private NavControllerMenu(MenuType<?> type, int id, Inventory inv, OnboardNavControllerBlockEntity be, boolean isClient) {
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

        // Player inventory (3x9 + hotbar)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inv, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inv, col, 8 + col * 18, 142));
        }

        // Logical index range where ghost link slots live in the UI
        this.ghostStartIndex = this.slots.size();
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

    private void applyTabVisibility() {
        boolean onCards = (this.activeTab == Tab.CARDS);
        if (this.diskSlot != null) this.diskSlot.setVisible(onCards);
        if (this.planSlot != null) this.planSlot.setVisible(onCards);
    }

    @Override
    public void clicked(int slotId, int button, @NotNull ClickType clickType, @NotNull Player player) {
        int ghostIndex = slotId - this.ghostStartIndex;
        if (this.activeTab == Tab.LINKS && blockEntity != null && ghostIndex >= 0 && ghostIndex < blockEntity.ghostLinks.size()) {
            if (button == 2 || clickType == ClickType.CLONE) {
                blockEntity.setGhostLink(ghostIndex, ItemStack.EMPTY);
            } else {
                ItemStack carried = getCarried();
                blockEntity.setGhostLink(ghostIndex, carried.isEmpty() ? ItemStack.EMPTY : carried.copyWithCount(1));
            }
            return;
        }
        super.clicked(slotId, button, clickType, player);
    }

    @Override
    public @NotNull ItemStack quickMoveStack(@NotNull Player player, int index) {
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
}
