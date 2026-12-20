package com.panda.createnavigated.menu;

import com.panda.createnavigated.ModBlocks;
import com.panda.createnavigated.blockentity.ContraptionLinkBlockEntity;
import com.panda.createnavigated.route.network.RouteNetworkNodeType;
import com.panda.createnavigated.route.network.RouteNetworkSavedData.NetworkSummary;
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

public class ContraptionLinkMenu extends AbstractContainerMenu {

    public final BlockPos blockPos;
    public final @Nullable ContraptionLinkBlockEntity blockEntity;
    private final ContainerLevelAccess access;
    private final List<NetworkSummary> availableNetworks;
    private final @Nullable RouteNetworkNodeType hostType;

    // Registrate client constructor (reads synced network list directly from extraData)
    public ContraptionLinkMenu(MenuType<?> type, int id, Inventory inv, FriendlyByteBuf extraData) {
        super(type, id);
        this.blockPos = extraData.readBlockPos();
        BlockEntity be = inv.player.level().getBlockEntity(this.blockPos);
        this.blockEntity = be instanceof ContraptionLinkBlockEntity link ? link : null;
        this.access = ContainerLevelAccess.NULL;

        int count = Math.max(0, extraData.readVarInt());
        List<NetworkSummary> list = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            UUID netId = extraData.readUUID();
            String name = extraData.readUtf(64);
            int nodeCount = extraData.readVarInt();
            list.add(new NetworkSummary(netId, name, nodeCount));
        }
        this.availableNetworks = list;
        this.hostType = extraData.readBoolean()
                ? RouteNetworkNodeType.fromKey(extraData.readUtf(32))
                : null;
    }

    // Server constructor
    public ContraptionLinkMenu(MenuType<?> type, int id, Inventory inv, ContraptionLinkBlockEntity be) {
        super(type, id);
        this.blockPos = be.getBlockPos();
        this.blockEntity = be;
        this.access = be.getLevel() != null
                ? ContainerLevelAccess.create(be.getLevel(), this.blockPos)
                : ContainerLevelAccess.NULL;
        this.availableNetworks = List.of();
        this.hostType = be.getAttachedHostType();
    }

    public List<NetworkSummary> getAvailableNetworks() {
        return availableNetworks;
    }

    public @Nullable RouteNetworkNodeType getHostType() {
        return hostType;
    }

    @Override
    public @NotNull ItemStack quickMoveStack(@NotNull Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(@NotNull Player player) {
        return stillValid(access, player, ModBlocks.CONTRAPTION_LINK.get());
    }
}
