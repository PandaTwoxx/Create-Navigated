package com.panda.createnavigated.menu;

import com.panda.createnavigated.ModBlocks;
import com.panda.createnavigated.blockentity.RadarSensorBlockEntity;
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

public class RadarSensorMenu extends AbstractContainerMenu {

    public final BlockPos blockPos;
    public final @Nullable RadarSensorBlockEntity blockEntity;
    private final ContainerLevelAccess access;

    public RadarSensorMenu(MenuType<?> type, int id, Inventory inv, FriendlyByteBuf extraData) {
        super(type, id);
        this.blockPos = extraData.readBlockPos();
        BlockEntity be = inv.player.level().getBlockEntity(this.blockPos);
        this.blockEntity = be instanceof RadarSensorBlockEntity radar ? radar : null;
        this.access = ContainerLevelAccess.NULL;
    }

    public RadarSensorMenu(MenuType<?> type, int id, Inventory inv, RadarSensorBlockEntity be) {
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
        return stillValid(access, player, ModBlocks.RADAR_SENSOR.get());
    }
}
