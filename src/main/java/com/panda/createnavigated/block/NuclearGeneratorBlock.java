package com.panda.createnavigated.block;

import com.panda.createnavigated.ModBlockEntities;
import com.panda.createnavigated.blockentity.NuclearGeneratorBlockEntity;
import com.panda.createnavigated.util.WrenchHelper;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class NuclearGeneratorBlock extends Block implements EntityBlock, IWrenchable {

    public NuclearGeneratorBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected @NotNull ItemInteractionResult useItemOn(
            @NotNull ItemStack stack,
            @NotNull BlockState state,
            @NotNull Level level,
            @NotNull BlockPos pos,
            @NotNull Player player,
            @NotNull InteractionHand hand,
            @NotNull BlockHitResult hitResult
    ) {
        if (WrenchHelper.isWrench(stack)) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        if (level.getBlockEntity(pos) instanceof NuclearGeneratorBlockEntity generator) {
            if (!level.isClientSide) {
                ItemStack remainder = generator.tryInsertFuel(stack);
                if (remainder.getCount() != stack.getCount() && !player.getAbilities().instabuild) {
                    player.setItemInHand(hand, remainder);
                }
                player.displayClientMessage(generator.getStatusMessage(), true);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        return ModBlockEntities.NUCLEAR_GENERATOR.create(pos, state);
    }

    @Override
    public @Nullable <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            @NotNull Level level,
            @NotNull BlockState state,
            @NotNull BlockEntityType<T> type
    ) {
        if (level.isClientSide || type != ModBlockEntities.NUCLEAR_GENERATOR.get()) {
            return null;
        }
        return (lvl, pos, st, be) -> NuclearGeneratorBlockEntity.serverTick(lvl, pos, st, (NuclearGeneratorBlockEntity) be);
    }
}
