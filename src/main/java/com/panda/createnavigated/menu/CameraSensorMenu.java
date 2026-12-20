package com.panda.createnavigated.menu;

import com.panda.createnavigated.ModBlocks;
import com.panda.createnavigated.blockentity.CameraSensorBlockEntity;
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

public class CameraSensorMenu extends AbstractContainerMenu {

    public final BlockPos blockPos;
    public final @Nullable CameraSensorBlockEntity blockEntity;
    private final ContainerLevelAccess access;

    public CameraSensorMenu(MenuType<?> type, int id, Inventory inv, FriendlyByteBuf extraData) {
        super(type, id);
        this.blockPos = extraData.readBlockPos();
        BlockEntity be = inv.player.level().getBlockEntity(this.blockPos);
        this.blockEntity = be instanceof CameraSensorBlockEntity cam ? cam : null;
        this.access = ContainerLevelAccess.NULL;
    }

    public CameraSensorMenu(MenuType<?> type, int id, Inventory inv, CameraSensorBlockEntity be) {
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
        return stillValid(access, player, ModBlocks.CAMERA_SENSOR.get());
    }
}
