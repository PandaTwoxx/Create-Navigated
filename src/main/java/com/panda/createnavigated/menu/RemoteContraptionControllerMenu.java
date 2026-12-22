package com.panda.createnavigated.menu;

import com.panda.createnavigated.ModBlocks;
import com.panda.createnavigated.blockentity.RemoteContraptionControllerBlockEntity;
import com.panda.createnavigated.item.RoutePlanItem;
import com.panda.createnavigated.route.network.NetworkControllerSnapshot;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class RemoteContraptionControllerMenu extends AbstractContainerMenu {

    public static final int GUI_WIDTH = 336;
    public static final int GUI_HEIGHT = 244;
    public static final int INV_X = (GUI_WIDTH - 162) / 2;
    public static final int INV_Y = 162;
    public static final int PLAN_SLOT_X = 148;
    public static final int PLAN_SLOT_Y = 114;

    public enum Tab {
        CONTROL,
        DRIVE
    }

    public final BlockPos blockPos;
    public final @Nullable RemoteContraptionControllerBlockEntity blockEntity;
    private final ContainerLevelAccess access;
    private final ItemStackHandler planHandler;

    private Tab activeTab = Tab.CONTROL;
    private @Nullable UUID networkId;
    private String networkName = "";
    private List<NetworkControllerSnapshot> controllers = List.of();

    public RemoteContraptionControllerMenu(MenuType<?> type, int id, Inventory inv, FriendlyByteBuf extraData) {
        this(type, id, inv, resolveBlockEntity(inv, extraData.readBlockPos()));
    }

    public RemoteContraptionControllerMenu(MenuType<?> type, int id, Inventory inv, RemoteContraptionControllerBlockEntity be) {
        super(type, id);
        this.blockPos = be.getBlockPos();
        this.blockEntity = be;
        this.networkId = be.getRouteNetworkId();
        this.planHandler = be.planInventory;
        this.access = be.getLevel() != null
                ? ContainerLevelAccess.create(be.getLevel(), this.blockPos)
                : ContainerLevelAccess.NULL;

        // Slot 0: Route Plan upload/download slot (visible on Control tab)
        addSlot(new SlotItemHandler(planHandler, 0, PLAN_SLOT_X, PLAN_SLOT_Y) {
            @Override
            public boolean mayPlace(@NotNull ItemStack stack) {
                return stack.getItem() instanceof RoutePlanItem;
            }

            @Override
            public boolean isActive() {
                return activeTab == Tab.CONTROL;
            }
        });

        // Player inventory (3 rows)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inv, col + row * 9 + 9, INV_X + col * 18, INV_Y + row * 18));
            }
        }
        // Hotbar
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inv, col, INV_X + col * 18, INV_Y + 58));
        }
    }

    private static RemoteContraptionControllerBlockEntity resolveBlockEntity(Inventory inv, BlockPos pos) {
        BlockEntity be = inv.player.level().getBlockEntity(pos);
        if (be instanceof RemoteContraptionControllerBlockEntity remote) {
            return remote;
        }
        throw new IllegalStateException("Expected RemoteContraptionControllerBlockEntity at " + pos);
    }

    public void setActiveTab(Tab tab) {
        this.activeTab = tab;
    }

    public Tab getActiveTab() {
        return activeTab;
    }

    public void updateNetworkSnapshot(@Nullable UUID networkId, String networkName, List<NetworkControllerSnapshot> list) {
        this.networkId = networkId;
        this.networkName = networkName == null ? "" : networkName;
        this.controllers = new ArrayList<>(list);
    }

    public @Nullable UUID getNetworkId() { return networkId; }
    public String getNetworkName() { return networkName; }
    public List<NetworkControllerSnapshot> getControllers() { return controllers; }

    @Override
    public @NotNull ItemStack quickMoveStack(@NotNull Player player, int index) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot.hasItem()) {
            ItemStack stack = slot.getItem();
            result = stack.copy();
            if (index == 0) {
                if (!moveItemStackTo(stack, 1, this.slots.size(), true)) {
                    return ItemStack.EMPTY;
                }
            } else if (stack.getItem() instanceof RoutePlanItem) {
                if (!moveItemStackTo(stack, 0, 1, false)) {
                    return ItemStack.EMPTY;
                }
            } else {
                return ItemStack.EMPTY;
            }
            if (stack.isEmpty()) {
                slot.set(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
        }
        return result;
    }

    @Override
    public boolean stillValid(@NotNull Player player) {
        return stillValid(access, player, ModBlocks.REMOTE_CONTROLLER.get());
    }
}
