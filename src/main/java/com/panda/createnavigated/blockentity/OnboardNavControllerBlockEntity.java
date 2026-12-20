package com.panda.createnavigated.blockentity;

import com.panda.createnavigated.ModItems;
import com.panda.createnavigated.ModMenus;
import com.panda.createnavigated.menu.NavControllerMenu;
import com.panda.createnavigated.route.network.IRouteNetworkHost;
import com.panda.createnavigated.route.network.RouteNetworkNodeType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public class OnboardNavControllerBlockEntity extends BlockEntity implements MenuProvider, IRouteNetworkHost {
    public static final String[] CHANNEL_LABELS = {
            "Forward",
            "Backward",
            "Steer Left",
            "Steer Right",
            "Up",
            "Down"
    };

    public static final int CHANNEL_COUNT = 6;
    public static final int GHOST_LINK_COUNT = CHANNEL_COUNT * 2;


    public final ItemStackHandler inventory = new ItemStackHandler(2) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };

    public final NonNullList<ItemStack> ghostLinks = NonNullList.withSize(GHOST_LINK_COUNT, ItemStack.EMPTY);
    private @Nullable UUID routeNetworkId;

    public OnboardNavControllerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public RouteNetworkNodeType getRouteNetworkNodeType() {
        return RouteNetworkNodeType.ONBOARD_CONTROLLER;
    }

    @Override
    public void onRouteNetworkChanged(@Nullable UUID networkId) {
        this.routeNetworkId = networkId;
        setChanged();
    }

    public @Nullable UUID getRouteNetworkId() {
        return routeNetworkId;
    }

    public boolean isValidDisk(ItemStack stack) {
        return stack.is(ModItems.STORAGE_DISK.get());
    }

    public void setGhostLink(int index, ItemStack stack) {
        if (index < 0 || index >= ghostLinks.size()) return;
        ghostLinks.set(index, stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));
        setChanged();
    }

    @Override
    public @NotNull Component getDisplayName() {
        return Component.translatable("block.createnavigated.onboard_nav_controller");
    }

    @Override
    public AbstractContainerMenu createMenu(int id, @NotNull Inventory inv, @NotNull Player player) {
        return new NavControllerMenu(ModMenus.NAV_CONTROLLER.get(), id, inv, this);
    }

    @Override
    protected void saveAdditional(@NotNull CompoundTag tag, HolderLookup.@NotNull Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("Inventory", inventory.serializeNBT(registries));
        if (routeNetworkId != null) {
            tag.putUUID("RouteNetworkId", routeNetworkId);
        }

        ListTag ghosts = new ListTag();
        for (int i = 0; i < ghostLinks.size(); i++) {
            ItemStack stack = ghostLinks.get(i);
            if (!stack.isEmpty()) {
                CompoundTag entry = new CompoundTag();
                entry.putInt("Slot", i);
                entry.put("Item", stack.save(registries));
                ghosts.add(entry);
            }
        }
        tag.put("GhostLinks", ghosts);
    }

    @Override
    protected void loadAdditional(@NotNull CompoundTag tag, HolderLookup.@NotNull Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("Inventory", Tag.TAG_COMPOUND)) {
            inventory.deserializeNBT(registries, tag.getCompound("Inventory"));
        }
        routeNetworkId = tag.hasUUID("RouteNetworkId") ? tag.getUUID("RouteNetworkId") : null;

        ghostLinks.clear();
        for (int i = 0; i < GHOST_LINK_COUNT; i++) {
            ghostLinks.add(ItemStack.EMPTY);
        }
        if (tag.contains("GhostLinks", Tag.TAG_LIST)) {
            ListTag ghosts = tag.getList("GhostLinks", Tag.TAG_COMPOUND);
            for (Tag raw : ghosts) {
                CompoundTag entry = (CompoundTag) raw;
                int slot = entry.getInt("Slot");
                if (slot >= 0 && slot < GHOST_LINK_COUNT && entry.contains("Item", Tag.TAG_COMPOUND)) {
                    ItemStack parsed = ItemStack.parseOptional(registries, entry.getCompound("Item"));
                    ghostLinks.set(slot, parsed.isEmpty() ? ItemStack.EMPTY : parsed.copyWithCount(1));
                }
            }
        }
    }
}
