package com.panda.createnavigated.menu;

import com.panda.createnavigated.ModBlocks;
import com.panda.createnavigated.blockentity.LidarSensorBlockEntity;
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

public class LidarSensorMenu extends AbstractContainerMenu {

    public final BlockPos blockPos;
    public final @Nullable LidarSensorBlockEntity blockEntity;
    private final ContainerLevelAccess access;

    public LidarSensorMenu(MenuType<?> type, int id, Inventory inv, FriendlyByteBuf extraData) {
        super(type, id);
        this.blockPos = extraData.readBlockPos();
        BlockEntity be = inv.player.level().getBlockEntity(this.blockPos);
        this.blockEntity = be instanceof LidarSensorBlockEntity lidar ? lidar : null;
        this.access = ContainerLevelAccess.NULL;
    }

    public LidarSensorMenu(MenuType<?> type, int id, Inventory inv, LidarSensorBlockEntity be) {
        super(type, id);
        this.blockPos = be.getBlockPos();
        this.blockEntity = be;
        this.access = be.getLevel() != null
                ? ContainerLevelAccess.create(be.getLevel(), this.blockPos)
                : ContainerLevelAccess.NULL;
    }

    @Override
    public @NotNull ItemStack quickMoveStack(@NotNull Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(@NotNull Player player) {
        return stillValid(access, player, ModBlocks.LIDAR_SENSOR.get());
    }
}
