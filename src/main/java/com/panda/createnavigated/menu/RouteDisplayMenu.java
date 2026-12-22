package com.panda.createnavigated.menu;

import com.panda.createnavigated.ModBlocks;
import com.panda.createnavigated.blockentity.RouteDisplayBlockEntity;
import com.panda.createnavigated.route.network.NetworkControllerSnapshot;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class RouteDisplayMenu extends AbstractContainerMenu {

    public final BlockPos blockPos;
    public final @Nullable RouteDisplayBlockEntity blockEntity;
    private final ContainerLevelAccess access;

    private @Nullable UUID networkId;
    private String networkName = "";
    private List<NetworkControllerSnapshot> controllers = List.of();
    private boolean receivedSync = false;

    public RouteDisplayMenu(MenuType<?> type, int id, Inventory inv, FriendlyByteBuf extraData) {
        super(type, id);
        this.blockPos = extraData.readBlockPos();
        BlockEntity be = inv.player.level().getBlockEntity(this.blockPos);
        this.blockEntity = be instanceof RouteDisplayBlockEntity display ? display : null;
        this.networkId = this.blockEntity != null ? this.blockEntity.getRouteNetworkId() : null;
        this.access = ContainerLevelAccess.NULL;
    }

    public RouteDisplayMenu(MenuType<?> type, int id, Inventory inv, RouteDisplayBlockEntity be) {
        super(type, id);
        this.blockPos = be.getBlockPos();
        this.blockEntity = be;
        this.networkId = be.getRouteNetworkId();
        this.access = be.getLevel() != null
                ? ContainerLevelAccess.create(be.getLevel(), this.blockPos)
                : ContainerLevelAccess.NULL;
    }

    public void updateNetworkSnapshot(@Nullable UUID networkId, String networkName, List<NetworkControllerSnapshot> list) {
        this.networkId = networkId;
        this.networkName = networkName == null ? "" : networkName;
        this.controllers = new ArrayList<>(list);
        this.receivedSync = true;
    }

    public @Nullable UUID getNetworkId() { return networkId; }
    public String getNetworkName() { return networkName; }
    public List<NetworkControllerSnapshot> getControllers() { return controllers; }
    public boolean hasReceivedSync() { return receivedSync; }

    @Override
    public @NotNull ItemStack quickMoveStack(@NotNull Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(@NotNull Player player) {
        return stillValid(access, player, ModBlocks.ROUTE_DISPLAY.get());
    }
}
